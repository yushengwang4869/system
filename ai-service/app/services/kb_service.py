"""知识库文档入库、重建与索引编排。"""

from __future__ import annotations

import asyncio
import logging
from typing import Any

from app.core.config import get_settings
from app.core.errors import ApiException
from app.rag.chunker import build_product_text, split_text
from app.rag.embedding import embed_texts
from app.rag.indexer import qdrant_indexer
from app.rag.parser import extract_text
from app.rag.sparse import bm25_index
from app.repository import kb_repository

logger = logging.getLogger(__name__)


class KbService:
    """文档与商品知识库的统一入库入口。"""

    def __init__(self) -> None:
        self.settings = get_settings()
        self.indexer = qdrant_indexer

    def list_docs(self, status: str | None, page: int, size: int) -> dict[str, Any]:
        rows, total = kb_repository.list_docs(status, page, size)
        return {
            "records": [self.to_vo(row) for row in rows],
            "total": total,
            "page": page,
            "size": size,
            "pages": (total + size - 1) // size if size > 0 else 0,
        }

    async def create_upload(
        self,
        filename: str,
        title: str,
        source_type: str,
        data: bytes,
        user_id: int,
    ) -> dict[str, Any]:
        """解析上传文档并落库，索引在后台执行。"""
        if len(data) > self.settings.kb_max_file_size:
            raise ApiException(413, 41301, "文件超过 20MB")
        text = extract_text(filename, data)
        chunks = split_text(text)
        if not chunks:
            raise ApiException(400, 40001, "文档内容为空")
        doc_title = (title or filename).strip()[:128]
        doc_id = kb_repository.create_doc(doc_title, source_type, None, None, user_id)
        kb_repository.insert_chunks(
            doc_id, [{"content": chunk, "token_count": len(chunk)} for chunk in chunks]
        )
        doc = kb_repository.get_doc(doc_id)
        return self.to_vo(doc or {})

    async def process_doc(self, doc_id: int) -> None:
        """处理单个文档：商品文档重建商品分块，普通文档重嵌入已有分块。"""
        doc = kb_repository.get_doc(doc_id)
        if not doc:
            return
        kb_repository.update_doc(doc_id, "INDEXING", None, None)
        try:
            if doc["source_type"] == "PRODUCT":
                await self._rebuild_products(doc)
            else:
                await self._index_existing_chunks(doc)
        except Exception as exc:  # noqa: BLE001 - 索引失败需落库原因
            logger.exception("文档索引失败 doc_id=%s", doc_id)
            kb_repository.update_doc(doc_id, "FAILED", None, _error_message(exc))

    async def rebuild(self, doc_id: int | None, user_id: int) -> dict[str, Any]:
        """返回任务标识，实际索引在后台执行。"""
        if doc_id:
            return {"taskId": f"kb-{doc_id}", "docId": doc_id, "status": "RUNNING"}
        doc = kb_repository.get_product_doc()
        product_doc_id = (
            doc["id"]
            if doc
            else kb_repository.create_doc(
                self.settings.kb_product_doc_title, "PRODUCT", None, None, user_id
            )
        )
        return {"taskId": f"kb-{product_doc_id}", "docId": product_doc_id, "status": "RUNNING"}

    async def rebuild_all(self, user_id: int) -> None:
        """全量重建：商品库 + 所有普通文档。"""
        doc = kb_repository.get_product_doc()
        if not doc:
            product_doc_id = kb_repository.create_doc(
                self.settings.kb_product_doc_title, "PRODUCT", None, None, user_id
            )
        else:
            product_doc_id = doc["id"]
        await self.process_doc(product_doc_id)
        rows, _ = kb_repository.list_docs(None, 1, 1000)
        for row in rows:
            if row["source_type"] != "PRODUCT":
                await self.process_doc(row["id"])

    async def delete_doc(self, doc_id: int) -> None:
        doc = kb_repository.get_doc(doc_id)
        if not doc:
            raise LookupError("文档不存在")
        try:
            await asyncio.to_thread(self.indexer.delete_doc, doc_id)
        except Exception as exc:  # noqa: BLE001 - 向量库不可用时仍允许删除元数据
            logger.warning("删除向量失败 doc_id=%s error=%s", doc_id, exc)
        kb_repository.delete_chunks(doc_id)
        kb_repository.delete_doc(doc_id)
        bm25_index.invalidate()

    async def _index_existing_chunks(self, doc: dict[str, Any]) -> None:
        chunks = kb_repository.list_chunks(doc["id"])
        if not chunks:
            kb_repository.update_doc(doc["id"], "FAILED", 0, "没有可索引的分块")
            return
        await self._embed_and_upsert(doc, chunks)

    async def _rebuild_products(self, doc: dict[str, Any]) -> None:
        products = kb_repository.list_active_products()
        tiers = kb_repository.list_price_tiers([int(item["id"]) for item in products])
        kb_repository.delete_chunks(doc["id"])
        await asyncio.to_thread(self.indexer.delete_doc, doc["id"])
        if not products:
            kb_repository.update_doc(doc["id"], "READY", 0, None)
            bm25_index.invalidate()
            return
        rows = []
        for item in products:
            text = build_product_text(item, tiers.get(int(item["id"]), []))
            rows.append(
                {
                    "content": text,
                    "product_id": int(item["id"]),
                    "token_count": len(text),
                }
            )
        kb_repository.insert_chunks(doc["id"], rows)
        await self._embed_and_upsert(doc, kb_repository.list_chunks(doc["id"]))

    async def _embed_and_upsert(self, doc: dict[str, Any], chunks: list[dict[str, Any]]) -> None:
        contents = [chunk["content"] for chunk in chunks]
        vectors = await embed_texts(contents)
        points = [
            {
                "id": chunk["id"],
                "vector": vector,
                "payload": {
                    "doc_id": doc["id"],
                    "chunk_id": chunk["id"],
                    "title": doc["title"],
                    "source_type": doc["source_type"],
                    "product_id": chunk.get("product_id"),
                    "content": chunk["content"],
                },
            }
            for chunk, vector in zip(chunks, vectors, strict=True)
        ]
        await asyncio.to_thread(self.indexer.delete_doc, doc["id"])
        await asyncio.to_thread(self.indexer.upsert, points)
        kb_repository.update_chunk_points(
            [(str(point["id"]), int(point["id"])) for point in points]
        )
        kb_repository.update_doc(doc["id"], "READY", len(chunks), None)
        bm25_index.invalidate()

    @staticmethod
    def to_vo(row: dict[str, Any]) -> dict[str, Any]:
        return {
            "id": int(row["id"]),
            "title": row.get("title", ""),
            "sourceType": row.get("source_type", ""),
            "sourceId": row.get("source_id"),
            "fileUrl": row.get("file_url"),
            "status": row.get("status", "PENDING"),
            "chunkCount": int(row.get("chunk_count") or 0),
            "errorMsg": row.get("error_msg"),
            "createdBy": row.get("created_by"),
            "createdAt": _format_time(row.get("created_at")),
            "updatedAt": _format_time(row.get("updated_at")),
        }


def _error_message(exc: Exception) -> str:
    name = type(exc).__name__
    if "Qdrant" in name or "Connection" in name:
        return "向量库连接失败"
    text = str(exc).strip()
    return text[:500] if text else "索引失败"


def _format_time(value: Any) -> str | None:
    if not value:
        return None
    if hasattr(value, "strftime"):
        return value.strftime("%Y-%m-%d %H:%M:%S")
    return str(value)


kb_service = KbService()
