"""评测集、评测结果与报告数据访问。"""

from __future__ import annotations

import json
from typing import Any

from app.repository.base import execute, query_all, query_one


def list_cases(
    case_ids: list[int] | None = None, enabled_only: bool = True
) -> list[dict[str, Any]]:
    conditions = []
    params: list[Any] = []
    if enabled_only:
        conditions.append("status = 1")
    if case_ids:
        placeholders = ",".join(["%s"] * len(case_ids))
        conditions.append(f"id IN ({placeholders})")
        params.extend(case_ids)
    where = f"WHERE {' AND '.join(conditions)}" if conditions else ""
    rows = query_all(f"SELECT * FROM ai_eval_case {where} ORDER BY id", tuple(params))
    for row in rows:
        row["expected_product_ids"] = _load_list(row.get("expected_product_ids"))
    return rows


def insert_run(
    case_id: int,
    top5: list[int],
    recall_at5: float,
    mrr: float,
    latency_ms: int,
    model: str,
) -> int:
    return execute(
        """
        INSERT INTO ai_eval_run (case_id, top5, recall_at5, mrr, latency_ms, model)
        VALUES (%s, %s, %s, %s, %s, %s)
        """,
        (
            case_id,
            json.dumps(top5),
            round(recall_at5, 3),
            round(mrr, 3),
            latency_ms,
            model[:64],
        ),
    )


def latest_report() -> dict[str, Any] | None:
    """聚合每个用例最近一次运行结果。"""
    row = query_one(
        """
        SELECT COUNT(*) AS case_count,
               COALESCE(AVG(r.recall_at5), 0) AS recall_at5,
               COALESCE(AVG(r.mrr), 0) AS mrr,
               COALESCE(AVG(r.latency_ms), 0) AS avg_latency_ms
        FROM ai_eval_run r
        JOIN (SELECT case_id, MAX(id) AS max_id FROM ai_eval_run GROUP BY case_id) t
          ON t.max_id = r.id
        """
    )
    if not row:
        return None
    row["recall_at5"] = round(float(row["recall_at5"]), 3)
    row["mrr"] = round(float(row["mrr"]), 3)
    row["avg_latency_ms"] = int(row["avg_latency_ms"])
    return row


def category_report() -> list[dict[str, Any]]:
    rows = query_all(
        """
        SELECT c.category,
               COUNT(*) AS case_count,
               ROUND(AVG(r.recall_at5), 3) AS recall_at5,
               ROUND(AVG(r.mrr), 3) AS mrr,
               ROUND(AVG(r.latency_ms), 0) AS avg_latency_ms
        FROM ai_eval_run r
        JOIN ai_eval_case c ON c.id = r.case_id
        JOIN (SELECT case_id, MAX(id) AS max_id FROM ai_eval_run GROUP BY case_id) t
          ON t.max_id = r.id
        GROUP BY c.category
        ORDER BY c.category
        """
    )
    return [
        {
            "category": row["category"],
            "caseCount": int(row["case_count"]),
            "recallAt5": float(row["recall_at5"] or 0),
            "mrr": float(row["mrr"] or 0),
            "avgLatencyMs": int(row["avg_latency_ms"] or 0),
        }
        for row in rows
    ]


def count_cases() -> int:
    row = query_one("SELECT COUNT(*) AS total FROM ai_eval_case")
    return int((row or {}).get("total", 0))


def insert_case(
    query: str,
    expected_product_ids: list[int],
    category: str,
    difficulty: str,
) -> int:
    return execute(
        """
        INSERT INTO ai_eval_case (query, expected_product_ids, category, difficulty, status)
        VALUES (%s, %s, %s, %s, 1)
        """,
        (query[:512], json.dumps(expected_product_ids), category, difficulty),
    )


def _load_list(value: Any) -> list[int]:
    if isinstance(value, list):
        return [int(item) for item in value]
    if not value:
        return []
    try:
        return [int(item) for item in json.loads(value)]
    except (TypeError, json.JSONDecodeError, ValueError):
        return []
