"""Qdrant 向量索引维护。"""

from __future__ import annotations

import logging
from typing import Any

from qdrant_client import QdrantClient
from qdrant_client.http import models

from app.core.config import get_settings

logger = logging.getLogger(__name__)

VECTOR_NAME = "dense"


class QdrantIndexer:
    """负责集合创建、点写入与按文档删除。"""

    def __init__(self) -> None:
        settings = get_settings()
        self.url = settings.qdrant_url
        self.collection = settings.qdrant_collection
        self.dimension = settings.embedding_dim
        self._ready = False

    def client(self) -> QdrantClient:
        return QdrantClient(url=self.url, timeout=30)

    def ensure_collection(self, client: QdrantClient | None = None) -> None:
        """首次使用自动建集合，使用 1024 维余弦距离。"""
        if self._ready:
            return
        qdrant = client or self.client()
        if not qdrant.collection_exists(self.collection):
            qdrant.create_collection(
                collection_name=self.collection,
                vectors_config={
                    VECTOR_NAME: models.VectorParams(
                        size=self.dimension, distance=models.Distance.COSINE
                    )
                },
            )
            logger.info("已创建 Qdrant 集合 %s", self.collection)
        self._ready = True

    def upsert(self, points: list[dict[str, Any]]) -> None:
        """points: {id, vector, payload}。"""
        if not points:
            return
        client = self.client()
        self.ensure_collection(client)
        client.upsert(
            collection_name=self.collection,
            points=[
                models.PointStruct(
                    id=int(point["id"]),
                    vector={VECTOR_NAME: point["vector"]},
                    payload=point["payload"],
                )
                for point in points
            ],
            wait=True,
        )

    def search(self, vector: list[float], top_k: int) -> list[dict[str, Any]]:
        """向量召回，返回带 payload 的候选。"""
        client = self.client()
        self.ensure_collection(client)
        hits = client.search(
            collection_name=self.collection,
            query_vector=(VECTOR_NAME, vector),
            limit=top_k,
            with_payload=True,
        )
        return [
            {"id": int(hit.id), "score": float(hit.score), "payload": hit.payload or {}}
            for hit in hits
        ]

    def delete_doc(self, doc_id: int) -> None:
        client = self.client()
        if not client.collection_exists(self.collection):
            return
        client.delete(
            collection_name=self.collection,
            points_selector=models.FilterSelector(
                filter=models.Filter(
                    must=[
                        models.FieldCondition(
                            key="doc_id", match=models.MatchValue(value=int(doc_id))
                        )
                    ]
                )
            ),
            wait=True,
        )


qdrant_indexer = QdrantIndexer()
