"""按 IP 的滑动窗口限流，单 worker 部署下使用进程内计数。"""

from __future__ import annotations

import time
from collections import defaultdict, deque

from fastapi import Request

from app.core.config import get_settings
from app.core.errors import ApiException


class SlidingWindowLimiter:
    """每个 key 在时间窗口内最多允许固定次数。"""

    def __init__(self, limit: int, window_seconds: int = 60) -> None:
        self.limit = limit
        self.window_seconds = window_seconds
        self._hits: dict[str, deque[float]] = defaultdict(deque)

    def allow(self, key: str) -> bool:
        now = time.time()
        bucket = self._hits[key]
        while bucket and bucket[0] <= now - self.window_seconds:
            bucket.popleft()
        if len(bucket) >= self.limit:
            return False
        bucket.append(now)
        return True

    def reset(self) -> None:
        self._hits.clear()


chat_limiter = SlidingWindowLimiter(get_settings().chat_rate_limit_per_minute)


def client_ip(request: Request) -> str:
    """优先取反向代理传递的真实 IP。"""
    forwarded = request.headers.get("x-forwarded-for")
    if forwarded:
        return forwarded.split(",")[0].strip()
    if request.client:
        return request.client.host
    return "unknown"


def check_chat_rate(request: Request) -> None:
    """AI 对话按 IP 限流，超限返回 42901。"""
    if not chat_limiter.allow(client_ip(request)):
        raise ApiException(429, 42901, "操作过于频繁，请稍后再试")
