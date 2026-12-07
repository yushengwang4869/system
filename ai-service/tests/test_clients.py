"""客户端解析与超时配置单测。"""

from __future__ import annotations

from app.clients.llm import LlmClient
from app.core.config import Settings, get_settings


def test_llm_parse_stream_line() -> None:
    line = 'data: {"choices":[{"delta":{"content":"推荐"}}]}'
    assert LlmClient._parse_line(line) == "推荐"
    assert LlmClient._parse_line("data: [DONE]") == ""
    assert LlmClient._parse_line("event: ping") == ""


def test_client_timeouts_from_config() -> None:
    client = LlmClient()
    timeout = client._timeout()
    settings = get_settings()
    assert timeout.connect == settings.connect_timeout_seconds
    assert timeout.read == settings.request_timeout_seconds


def test_rerank_endpoint_from_compatible_base() -> None:
    settings = Settings(
        rerank_base_url="https://example.com/compatible-mode/v1",
        rerank_api_key="k",
    )
    assert settings.rerank_endpoint == (
        "https://example.com/api/v1/services/rerank/text-rerank/text-rerank"
    )
