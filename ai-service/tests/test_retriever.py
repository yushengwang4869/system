"""检索降级与 Rerank 单测。"""

from __future__ import annotations

import pytest

from app.clients.base import AiUnavailableError
from app.rag.retriever import HybridRetriever


class FakeEmbedder:
    async def embed(self, texts: list[str]) -> list[list[float]]:
        return [[0.1, 0.2] for _ in texts]


class FakeIndexer:
    def __init__(self, hits: list[dict]) -> None:
        self.hits = hits

    def search(self, vector: list[float], top_k: int) -> list[dict]:
        return self.hits[:top_k]

    def delete_doc(self, doc_id: int) -> None:
        return None

    def upsert(self, points: list[dict]) -> None:
        return None


class FakeReranker:
    def __init__(self, fail: bool = False) -> None:
        self.fail = fail

    async def rerank(self, query: str, documents: list[str], top_n: int):
        if self.fail:
            raise AiUnavailableError("rerank down")
        return [(index, 1.0 - index * 0.1) for index in range(min(top_n, len(documents)))]


def _hit(chunk_id: int, title: str) -> dict:
    return {
        "id": chunk_id,
        "score": 0.9,
        "payload": {
            "doc_id": 1,
            "title": title,
            "source_type": "MANUAL",
            "product_id": 1001,
            "content": title,
        },
    }


@pytest.mark.asyncio
async def test_retrieve_returns_top5(monkeypatch) -> None:
    monkeypatch.setattr("app.rag.retriever.bm25_index.search", lambda query, top_k: [])
    retriever = HybridRetriever(
        embedder=FakeEmbedder(),
        reranker=FakeReranker(),
        indexer=FakeIndexer([_hit(1, "A"), _hit(2, "B")]),
    )
    evidence = await retriever.retrieve("体能考核", rerank_top_k=5)
    assert [item["chunkId"] for item in evidence] == [1, 2]
    assert evidence[0]["productId"] == 1001


@pytest.mark.asyncio
async def test_retrieve_falls_back_when_rerank_fails(monkeypatch) -> None:
    monkeypatch.setattr("app.rag.retriever.bm25_index.search", lambda query, top_k: [])
    retriever = HybridRetriever(
        embedder=FakeEmbedder(),
        reranker=FakeReranker(fail=True),
        indexer=FakeIndexer([_hit(1, "A"), _hit(2, "B")]),
    )
    evidence = await retriever.retrieve("体能考核")
    assert len(evidence) == 2
    assert evidence[0]["chunkId"] == 1


@pytest.mark.asyncio
async def test_retrieve_empty_query() -> None:
    retriever = HybridRetriever(
        embedder=FakeEmbedder(), reranker=FakeReranker(), indexer=FakeIndexer([])
    )
    assert await retriever.retrieve("  ") == []
