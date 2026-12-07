"""混合检索：dense + BM25、RRF 融合、Rerank 精排。"""

from __future__ import annotations

import asyncio
import logging
from typing import Any

from app.clients.base import AiClientError
from app.clients.embedding import get_embedding_client
from app.clients.rerank import get_rerank_client
from app.core.config import get_settings
from app.rag.fusion import dedupe_ranking, reciprocal_rank_fusion
from app.rag.indexer import qdrant_indexer
from app.rag.sparse import bm25_index
from app.repository import kb_repository

logger = logging.getLogger(__name__)


class HybridRetriever:
    """先双路召回 Top20，再 RRF 融合并按需 Rerank 取 Top5。"""

    def __init__(self, embedder=None, reranker=None, indexer=None) -> None:
        self.settings = get_settings()
        self.embedder = embedder or get_embedding_client()
        self.reranker = reranker or get_rerank_client()
        self.indexer = indexer or qdrant_indexer

    async def retrieve(
        self, query: str, top_k: int | None = None, rerank_top_k: int | None = None
    ) -> list[dict[str, Any]]:
        """返回证据列表；任一路失败时降级，不阻断对话。"""
        text = (query or "").strip()
        if not text:
            return []
        limit = top_k or self.settings.retrieval_top_k
        final_k = rerank_top_k or self.settings.rerank_top_k

        dense, sparse = await asyncio.gather(
            self._dense(text, limit), asyncio.to_thread(bm25_index.search, text, limit)
        )
        dense_ids = [item["id"] for item in dense]
        sparse_ids = [item_id for item_id, _ in sparse]
        if not dense_ids and not sparse_ids:
            return []

        fused = reciprocal_rank_fusion(
            [dedupe_ranking(dense_ids), dedupe_ranking(sparse_ids)], self.settings.rrf_k
        )[: min(limit, len(dense_ids) + len(sparse_ids))]
        candidates = self._merge_candidates(fused, dense)
        return await self._rerank(text, list(candidates.values()), final_k)

    async def _dense(self, query: str, limit: int) -> list[dict[str, Any]]:
        try:
            vectors = await self.embedder.embed([query])
            if not vectors or not vectors[0]:
                return []
            return await asyncio.to_thread(self.indexer.search, vectors[0], limit)
        except Exception as exc:  # noqa: BLE001 - 向量路失败时降级到 BM25
            logger.warning("dense 召回失败，降级 BM25: %s", exc)
            return []

    def _merge_candidates(
        self,
        fused: list[tuple[int, float]],
        dense: list[dict[str, Any]],
    ) -> dict[int, dict[str, Any]]:
        payloads = {item["id"]: item["payload"] for item in dense}
        missing = [item_id for item_id, _ in fused if item_id not in payloads]
        db_rows = kb_repository.get_chunks_by_ids(missing) if missing else {}
        candidates: dict[int, dict[str, Any]] = {}
        for chunk_id, score in fused:
            payload = payloads.get(chunk_id)
            if payload:
                candidates[chunk_id] = {
                    "chunkId": chunk_id,
                    "docId": payload.get("doc_id"),
                    "title": payload.get("title", ""),
                    "sourceType": payload.get("source_type", ""),
                    "productId": payload.get("product_id"),
                    "content": payload.get("content", ""),
                    "score": score,
                }
                continue
            row = db_rows.get(chunk_id)
            if row:
                candidates[chunk_id] = {
                    "chunkId": chunk_id,
                    "docId": row.get("doc_id"),
                    "title": row.get("title", ""),
                    "sourceType": row.get("source_type", ""),
                    "productId": row.get("product_id"),
                    "content": row.get("content", ""),
                    "score": score,
                }
        return candidates

    async def _rerank(
        self, query: str, candidates: list[dict[str, Any]], top_k: int
    ) -> list[dict[str, Any]]:
        if not candidates:
            return []
        documents = [item["content"] for item in candidates]
        try:
            ranked = await self.reranker.rerank(query, documents, top_k)
        except AiClientError as exc:
            logger.warning("rerank 失败，回退 RRF 顺序: %s", exc)
            return candidates[:top_k]
        results: list[dict[str, Any]] = []
        used: set[int] = set()
        for index, score in ranked:
            if 0 <= index < len(candidates) and index not in used:
                item = dict(candidates[index])
                item["rerankScore"] = score
                results.append(item)
                used.add(index)
        for index, item in enumerate(candidates):
            if len(results) >= top_k:
                break
            if index not in used:
                extra = dict(item)
                extra["rerankScore"] = None
                results.append(extra)
        threshold = self.settings.retrieval_min_score
        filtered = [
            item
            for item in results
            if item.get("rerankScore") is None or item["rerankScore"] >= threshold
        ]
        return filtered[:top_k]


_retriever: HybridRetriever | None = None


def get_retriever() -> HybridRetriever:
    """进程内单例。"""
    global _retriever
    if _retriever is None:
        _retriever = HybridRetriever()
    return _retriever
