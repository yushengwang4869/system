"""知识库文档、分块与商品只读数据访问。"""

from __future__ import annotations

import json
from decimal import Decimal
from typing import Any

from app.repository.base import execute, execute_many, query_all, query_one


def list_docs(status: str | None, page: int, size: int) -> tuple[list[dict[str, Any]], int]:
    where = "WHERE status = %s" if status else ""
    params: tuple[Any, ...] = (status,) if status else ()
    rows = query_all(
        f"""
        SELECT id, title, source_type, source_id, file_url, status, chunk_count,
               error_msg, created_by, created_at, updated_at
        FROM ai_kb_doc {where}
        ORDER BY updated_at DESC, id DESC LIMIT %s OFFSET %s
        """,
        (*params, size, (page - 1) * size),
    )
    total = query_one(f"SELECT COUNT(*) AS total FROM ai_kb_doc {where}", params)
    return rows, int((total or {}).get("total", 0))


def get_doc(doc_id: int) -> dict[str, Any] | None:
    return query_one("SELECT * FROM ai_kb_doc WHERE id = %s", (doc_id,))


def create_doc(
    title: str,
    source_type: str,
    source_id: int | None,
    file_url: str | None,
    created_by: int,
) -> int:
    return execute(
        """
        INSERT INTO ai_kb_doc (title, source_type, source_id, file_url, status, created_by)
        VALUES (%s, %s, %s, %s, 'PENDING', %s)
        """,
        (title[:128], source_type, source_id, file_url, created_by),
    )


def update_doc(
    doc_id: int,
    status: str,
    chunk_count: int | None = None,
    error_msg: str | None = None,
) -> None:
    execute(
        """
        UPDATE ai_kb_doc
        SET status = %s, chunk_count = COALESCE(%s, chunk_count),
            error_msg = %s, updated_at = NOW()
        WHERE id = %s
        """,
        (status, chunk_count, error_msg[:512] if error_msg else None, doc_id),
    )


def delete_doc(doc_id: int) -> None:
    execute("DELETE FROM ai_kb_doc WHERE id = %s", (doc_id,))


def get_product_doc() -> dict[str, Any] | None:
    return query_one("SELECT * FROM ai_kb_doc WHERE source_type = 'PRODUCT' ORDER BY id LIMIT 1")


def insert_chunks(doc_id: int, chunks: list[dict[str, Any]]) -> list[int]:
    """批量写入分块并返回自增 ID，顺序与入参一致。"""
    ids: list[int] = []
    for index, chunk in enumerate(chunks):
        chunk_id = execute(
            """
            INSERT INTO ai_kb_chunk (doc_id, chunk_no, content, product_id, token_count)
            VALUES (%s, %s, %s, %s, %s)
            """,
            (
                doc_id,
                index,
                chunk["content"],
                chunk.get("product_id"),
                chunk.get("token_count"),
            ),
        )
        ids.append(chunk_id)
    return ids


def update_chunk_points(pairs: list[tuple[str, int]]) -> None:
    execute_many(
        "UPDATE ai_kb_chunk SET qdrant_point_id = %s WHERE id = %s",
        [(point_id, chunk_id) for point_id, chunk_id in pairs],
    )


def list_chunks(doc_id: int | None = None) -> list[dict[str, Any]]:
    where = "WHERE c.doc_id = %s" if doc_id else ""
    params: tuple[Any, ...] = (doc_id,) if doc_id else ()
    return query_all(
        f"""
        SELECT c.id, c.doc_id, c.chunk_no, c.content, c.product_id,
               d.title, d.source_type
        FROM ai_kb_chunk c
        JOIN ai_kb_doc d ON d.id = c.doc_id
        {where}
        ORDER BY c.doc_id, c.chunk_no
        """,
        params,
    )


def delete_chunks(doc_id: int) -> None:
    execute("DELETE FROM ai_kb_chunk WHERE doc_id = %s", (doc_id,))


def get_chunks_by_ids(chunk_ids: list[int]) -> dict[int, dict[str, Any]]:
    if not chunk_ids:
        return {}
    placeholders = ",".join(["%s"] * len(chunk_ids))
    rows = query_all(
        f"""
        SELECT c.id, c.doc_id, c.chunk_no, c.content, c.product_id,
               d.title, d.source_type
        FROM ai_kb_chunk c
        JOIN ai_kb_doc d ON d.id = c.doc_id
        WHERE c.id IN ({placeholders})
        """,
        tuple(chunk_ids),
    )
    return {int(row["id"]): row for row in rows}


def list_active_products() -> list[dict[str, Any]]:
    """只读在售商品，用于商品知识库重建。"""
    return query_all(
        """
        SELECT p.id, p.code, p.name, p.unit, p.base_price, p.cost_price, p.params,
               p.tags, p.description, p.min_qty, p.max_qty, c.name AS category_name
        FROM product p
        LEFT JOIN product_category c ON c.id = p.category_id
        WHERE p.deleted = 0 AND p.status = 1
        ORDER BY p.id
        """
    )


def list_price_tiers(product_ids: list[int]) -> dict[int, list[dict[str, Any]]]:
    if not product_ids:
        return {}
    placeholders = ",".join(["%s"] * len(product_ids))
    rows = query_all(
        f"""
        SELECT product_id, min_qty, max_qty, price
        FROM product_price_tier
        WHERE product_id IN ({placeholders})
        ORDER BY product_id, min_qty
        """,
        tuple(product_ids),
    )
    grouped: dict[int, list[dict[str, Any]]] = {}
    for row in rows:
        grouped.setdefault(int(row["product_id"]), []).append(row)
    return grouped


def get_products_by_ids(product_ids: list[int]) -> dict[int, dict[str, Any]]:
    if not product_ids:
        return {}
    placeholders = ",".join(["%s"] * len(product_ids))
    rows = query_all(
        f"""
        SELECT id, code, name, unit, base_price, min_qty, max_qty, status, deleted
        FROM product WHERE id IN ({placeholders})
        """,
        tuple(product_ids),
    )
    return {int(row["id"]): row for row in rows}


def load_json(value: Any) -> Any:
    """把 JSON 字段转为 Python 结构。"""
    if not value:
        return None
    if isinstance(value, dict | list):
        return value
    try:
        return json.loads(value)
    except (TypeError, json.JSONDecodeError):
        return None


def to_decimal(value: Any) -> Decimal:
    """统一金额精度。"""
    return Decimal(str(value or 0))
