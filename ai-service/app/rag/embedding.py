"""向量化辅助。"""

from __future__ import annotations

from app.clients.embedding import get_embedding_client


async def embed_texts(texts: list[str]) -> list[list[float]]:
    """批量向量化。"""
    return await get_embedding_client().embed(texts)


async def embed_query(query: str) -> list[float]:
    """单条查询向量化。"""
    vectors = await get_embedding_client().embed([query])
    return vectors[0] if vectors else []
