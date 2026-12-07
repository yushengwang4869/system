"""云端调用公共封装：超时 5s/60s、失败重试 1 次、统一异常。

所有云端密钥只从环境变量读取，不下发给前端，也不写日志。
"""

from __future__ import annotations

import asyncio
import logging
from typing import Any

import httpx

from app.core.config import get_settings

logger = logging.getLogger(__name__)

CONNECT_RETRIES = 1


class AiClientError(Exception):
    """云端调用异常，携带对前端友好的业务码。"""

    code: int = 50001
    retryable: bool = True

    def __init__(self, message: str) -> None:
        super().__init__(message)
        self.message = message


class AiUnavailableError(AiClientError):
    """云端不可达或返回非预期结果。"""

    code = 50301


class AiTimeoutError(AiClientError):
    """云端超过 60 秒未完成。"""

    code = 50401


class BaseAiClient:
    """OpenAI 兼容风格的基础客户端。"""

    def __init__(self, base_url: str, api_key: str) -> None:
        self.base_url = base_url.rstrip("/")
        self.api_key = api_key
        settings = get_settings()
        self.connect_timeout = settings.connect_timeout_seconds
        self.request_timeout = settings.request_timeout_seconds

    def _headers(self) -> dict[str, str]:
        return {
            "Authorization": f"Bearer {self.api_key}",
            "Content-Type": "application/json",
        }

    def _timeout(self) -> httpx.Timeout:
        return httpx.Timeout(
            connect=self.connect_timeout,
            read=self.request_timeout,
            write=self.request_timeout,
            pool=self.connect_timeout,
        )

    def _client(self) -> httpx.AsyncClient:
        return httpx.AsyncClient(timeout=self._timeout())

    async def post_json(self, path: str, payload: dict[str, Any]) -> dict[str, Any]:
        """发送 JSON 请求；连接失败/超时/5xx 重试 1 次。"""
        url = path if path.startswith("http") else f"{self.base_url}{path}"
        last_error: Exception | None = None
        for attempt in range(CONNECT_RETRIES + 1):
            try:
                async with self._client() as client:
                    response = await client.post(url, headers=self._headers(), json=payload)
                if response.status_code >= 500:
                    last_error = AiUnavailableError("云端服务暂时不可用")
                    if attempt < CONNECT_RETRIES:
                        await asyncio.sleep(0.2)
                        continue
                    raise last_error
                if response.status_code >= 400:
                    logger.warning("云端请求失败 status=%s path=%s", response.status_code, path)
                    raise AiUnavailableError("云端请求失败")
                return response.json()
            except (httpx.ConnectError, httpx.ConnectTimeout, httpx.ReadTimeout) as exc:
                last_error = exc
                if attempt < CONNECT_RETRIES:
                    await asyncio.sleep(0.2)
                    continue
                if isinstance(exc, httpx.ReadTimeout | httpx.ConnectTimeout):
                    raise AiTimeoutError("AI 响应超时") from exc
                raise AiUnavailableError("云端服务不可达") from exc
        raise AiUnavailableError("云端服务不可达") from last_error
