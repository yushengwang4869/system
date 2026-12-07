"""云端 Rerank 客户端（DashScope 文本重排协议）。"""

from __future__ import annotations

import logging

from app.clients.base import AiUnavailableError, BaseAiClient
from app.core.config import get_settings

logger = logging.getLogger(__name__)


class RerankClient(BaseAiClient):
    """把候选文档按与查询的相关性重排。"""

    def __init__(self) -> None:
        settings = get_settings()
        super().__init__(settings.rerank_base_url, settings.rerank_api_key)
        self.model = settings.rerank_model
        self.endpoint = settings.rerank_endpoint

    async def rerank(self, query: str, documents: list[str], top_n: int) -> list[tuple[int, float]]:
        """返回 (原始下标, 相关性分数) 列表，按分数倒序。"""
        if not query or not documents:
            return []
        body = await self.post_json(
            self.endpoint,
            {
                "model": self.model,
                "input": {"query": query, "documents": documents},
                "parameters": {"return_documents": False, "top_n": top_n},
            },
        )
        try:
            results = body["output"]["results"]
            ranked = [(int(item["index"]), float(item["relevance_score"])) for item in results]
        except (KeyError, TypeError, ValueError) as exc:
            raise AiUnavailableError("Rerank 返回格式异常") from exc
        return sorted(ranked, key=lambda pair: pair[1], reverse=True)[:top_n]


_rerank_client: RerankClient | None = None


def get_rerank_client() -> RerankClient:
    """进程内复用客户端。"""
    global _rerank_client
    if _rerank_client is None:
        _rerank_client = RerankClient()
    return _rerank_client
