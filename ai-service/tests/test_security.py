"""JWT 校验与限流单测。"""

from __future__ import annotations

import base64
import hashlib
import hmac
import json
import time

import pytest

from app.core.config import get_settings
from app.core.errors import ApiException
from app.core.rate_limit import SlidingWindowLimiter
from app.core.security import decode_token


def _token(payload: dict, secret: str, alg: str = "HS256") -> str:
    header = {"alg": alg, "typ": "JWT"}
    parts = [_b64(json.dumps(header)), _b64(json.dumps(payload))]
    signature = hmac.new(secret.encode(), ".".join(parts).encode(), hashlib.sha256).digest()
    parts.append(base64.urlsafe_b64encode(signature).rstrip(b"=").decode())
    return ".".join(parts)


def _b64(text: str) -> str:
    return base64.urlsafe_b64encode(text.encode()).rstrip(b"=").decode()


def test_decode_valid_token() -> None:
    secret = get_settings().jwt_secret
    token = _token(
        {"sub": "7", "username": "demo", "role": "VIEWER", "exp": int(time.time()) + 60},
        secret,
    )
    user = decode_token(token)
    assert user.user_id == 7
    assert user.role == "VIEWER"


def test_decode_expired_token() -> None:
    secret = get_settings().jwt_secret
    token = _token({"sub": "7", "role": "VIEWER", "exp": int(time.time()) - 1}, secret)
    with pytest.raises(ApiException) as error:
        decode_token(token)
    assert error.value.code == 40101


def test_decode_bad_signature() -> None:
    token = _token({"sub": "7", "role": "VIEWER", "exp": int(time.time()) + 60}, "wrong")
    with pytest.raises(ApiException):
        decode_token(token)


def test_rate_limiter_blocks_after_limit() -> None:
    limiter = SlidingWindowLimiter(limit=2, window_seconds=60)
    assert limiter.allow("1.1.1.1")
    assert limiter.allow("1.1.1.1")
    assert not limiter.allow("1.1.1.1")
    assert limiter.allow("2.2.2.2")
