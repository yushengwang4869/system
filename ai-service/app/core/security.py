"""JWT 校验与权限依赖。

Java 后端签发 HS256 Token，载荷含 sub/username/role；AI 服务用共享密钥校验，
权限码通过 sys_role_permission 查询并做 60 秒缓存。
"""

from __future__ import annotations

import base64
import hashlib
import hmac
import json
import time
from dataclasses import dataclass

from fastapi import Depends, Header

from app.core.config import get_settings
from app.core.errors import ApiException

TOKEN_PREFIX = "Bearer "
READ_ONLY_ROLES = {"OBSERVER"}


@dataclass(frozen=True)
class UserContext:
    """当前登录用户。"""

    user_id: int
    username: str
    role: str


def _b64decode(value: str) -> bytes:
    padding = "=" * (-len(value) % 4)
    return base64.urlsafe_b64decode(value + padding)


def decode_token(token: str) -> UserContext:
    """校验 HS256 签名与过期时间，失败统一返回 40101。"""
    try:
        header_part, payload_part, signature_part = token.split(".")
        header = json.loads(_b64decode(header_part))
        if header.get("alg") != "HS256":
            raise ValueError("unsupported alg")
        expected = hmac.new(
            get_settings().jwt_secret.encode("utf-8"),
            f"{header_part}.{payload_part}".encode("ascii"),
            hashlib.sha256,
        ).digest()
        if not hmac.compare_digest(expected, _b64decode(signature_part)):
            raise ValueError("bad signature")
        payload = json.loads(_b64decode(payload_part))
        if int(payload.get("exp", 0)) <= int(time.time()):
            raise ValueError("expired")
        return UserContext(
            user_id=int(payload["sub"]),
            username=str(payload.get("username", "")),
            role=str(payload.get("role", "")),
        )
    except (ValueError, KeyError, TypeError, json.JSONDecodeError) as exc:
        raise ApiException(401, 40101, "未登录或登录已失效") from exc


def get_current_user(authorization: str | None = Header(default=None)) -> UserContext:
    """从 Authorization 头解析当前用户。"""
    if not authorization or not authorization.startswith(TOKEN_PREFIX):
        raise ApiException(401, 40101, "未登录或登录已失效")
    return decode_token(authorization[len(TOKEN_PREFIX) :].strip())


class PermissionCache:
    """按角色缓存权限码，避免每次请求查库。"""

    ttl_seconds = 60

    def __init__(self) -> None:
        self._store: dict[str, tuple[float, set[str]]] = {}

    def get(self, role: str) -> set[str]:
        cached = self._store.get(role)
        now = time.time()
        if cached and cached[0] > now:
            return cached[1]
        from app.repository.ai_repository import load_role_permissions

        permissions = load_role_permissions(role)
        self._store[role] = (now + self.ttl_seconds, permissions)
        return permissions

    def clear(self) -> None:
        self._store.clear()


permission_cache = PermissionCache()


def require_permission(code: str):
    """生成权限校验依赖。"""

    def checker(user: UserContext = Depends(get_current_user)) -> UserContext:
        if code not in permission_cache.get(user.role):
            raise ApiException(403, 40301, "无权限访问")
        return user

    return checker


def require_write_permission(code: str):
    """只读角色只允许查询，写接口统一拒绝。"""

    def checker(user: UserContext = Depends(require_permission(code))) -> UserContext:
        if user.role in READ_ONLY_ROLES:
            raise ApiException(403, 40301, "只读账号无写权限")
        return user

    return checker
