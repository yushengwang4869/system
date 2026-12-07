"""云端 Embedding 客户端。"""

from __future__ import annotations

import logging

from app.clients.base import AiUnavailableError, BaseAiClient
from app.core.config import get_settings

logger = logging.getLogger(__name__)


class EmbeddingClient(BaseAiClient):
    """OpenAI 兼容的文本向量化客户端。"""

    def __init__(self) -> None:
        settings = get_settings()
        super().__init__(settings.embedding_base_url, settings.embedding_api_key)
        self.model = settings.embedding_model
        self.batch_size = settings.embedding_batch_size

    async def embed(self, texts: list[str]) -> list[list[float]]:
        """批量向量化，保持与入参顺序一致。"""
        if not texts:
            return []
        vectors: list[list[float]] = []
        for start in range(0, len(texts), self.batch_size):
            batch = texts[start : start + self.batch_size]
            vectors.extend(await self._embed_batch(batch))
        return vectors

    async def _embed_batch(self, texts: list[str]) -> list[list[float]]:
        body = await self.post_json(
            "/embeddings",
            {"model": self.model, "input": texts, "encoding_format": "float"},
        )
        try:
            items = sorted(body["data"], key=lambda item: item["index"])
            vectors = [list(map(float, item["embedding"])) for item in items]
        except (KeyError, TypeError) as exc:
            raise AiUnavailableError("Embedding 返回格式异常") from exc
        if len(vectors) != len(texts) or any(not vector for vector in vectors):
            raise AiUnavailableError("Embedding 返回数量不一致")
        return vectors


_embedding_client: EmbeddingClient | None = None


def get_embedding_client() -> EmbeddingClient:
    """进程内复用客户端。"""
    global _embedding_client
    if _embedding_client is None:
        _embedding_client = EmbeddingClient()
    return _embedding_client
