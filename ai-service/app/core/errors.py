"""统一业务异常与响应封装，保持与 Java 后端一致的 Result 结构。"""

from __future__ import annotations

from typing import Any


class ApiException(Exception):
    """带 HTTP 状态与业务码的异常，由全局处理器转换为 Result。"""

    def __init__(self, status_code: int, code: int, message: str) -> None:
        super().__init__(message)
        self.status_code = status_code
        self.code = code
        self.message = message


def ok(data: Any = None) -> dict[str, Any]:
    """成功响应体。"""
    return {"code": 1, "msg": "success", "data": data, "traceId": ""}


def fail(code: int, message: str) -> dict[str, Any]:
    """失败响应体。"""
    return {"code": code, "msg": message, "data": None, "traceId": ""}
