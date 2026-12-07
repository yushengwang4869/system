"""云端大模型客户端：普通对话与流式输出。"""

from __future__ import annotations

import json
import logging
from collections.abc import AsyncIterator
from typing import Any

from app.clients.base import AiUnavailableError, BaseAiClient
from app.core.config import get_settings

logger = logging.getLogger(__name__)


class LlmClient(BaseAiClient):
    """OpenAI 兼容的 Chat Completions 客户端。"""

    def __init__(self) -> None:
        settings = get_settings()
        super().__init__(settings.llm_base_url, settings.llm_api_key)
        self.model = settings.llm_model
        self.temperature = settings.llm_temperature
        self.max_tokens = settings.llm_max_tokens

    async def chat(self, messages: list[dict[str, str]], max_tokens: int | None = None) -> str:
        """一次性对话，返回纯文本。"""
        payload = {
            "model": self.model,
            "messages": messages,
            "temperature": self.temperature,
            "max_tokens": max_tokens or self.max_tokens,
        }
        body = await self.post_json("/chat/completions", payload)
        try:
            content = body["choices"][0]["message"]["content"]
        except (KeyError, IndexError, TypeError) as exc:
            raise AiUnavailableError("大模型返回格式异常") from exc
        return (content or "").strip()

    async def stream_chat(self, messages: list[dict[str, str]]) -> AsyncIterator[str]:
        """流式对话，逐段产出文本增量。"""
        payload = {
            "model": self.model,
            "messages": messages,
            "temperature": self.temperature,
            "max_tokens": self.max_tokens,
            "stream": True,
        }
        async for chunk in self._stream_once(payload):
            yield chunk

    async def _stream_once(self, payload: dict[str, Any]) -> AsyncIterator[str]:
        url = f"{self.base_url}/chat/completions"
        async with self._client() as client:
            async with client.stream(
                "POST", url, headers=self._headers(), json=payload
            ) as response:
                if response.status_code >= 400:
                    logger.warning("大模型流式请求失败 status=%s", response.status_code)
                    raise AiUnavailableError("大模型流式请求失败")
                async for line in response.aiter_lines():
                    text = self._parse_line(line)
                    if text:
                        yield text

    @staticmethod
    def _parse_line(line: str) -> str:
        if not line or not line.startswith("data:"):
            return ""
        data = line[5:].strip()
        if not data or data == "[DONE]":
            return ""
        try:
            body = json.loads(data)
            choices = body.get("choices") or []
            delta = choices[0].get("delta", {}) if choices else {}
            return delta.get("content") or ""
        except (json.JSONDecodeError, IndexError, AttributeError):
            return ""


_llm_client: LlmClient | None = None


def get_llm_client() -> LlmClient:
    """进程内复用客户端，避免重复读取配置。"""
    global _llm_client
    if _llm_client is None:
        _llm_client = LlmClient()
    return _llm_client
