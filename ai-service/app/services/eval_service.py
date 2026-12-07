"""评测执行与报告。"""

from __future__ import annotations

import asyncio
import logging
import time
from typing import Any

from app.core.errors import ApiException
from app.rag.retriever import get_retriever
from app.repository import eval_repository

logger = logging.getLogger(__name__)

CONCURRENCY = 4


class EvalService:
    """对评测集执行检索，计算 Recall@5、MRR 与平均耗时。"""

    async def run(self, case_ids: list[int] | None = None) -> dict[str, Any]:
        cases = eval_repository.list_cases(case_ids)
        if not cases:
            raise ApiException(400, 40001, "没有可评测的用例")
        semaphore = asyncio.Semaphore(CONCURRENCY)

        async def worker(case: dict[str, Any]) -> dict[str, Any]:
            async with semaphore:
                started = time.perf_counter()
                evidence = await get_retriever().retrieve(case["query"], 20, 5)
                latency = int((time.perf_counter() - started) * 1000)
            top5 = _product_ids(evidence)
            expected = [int(item) for item in case["expected_product_ids"]]
            recall = _recall(top5, expected)
            mrr = _mrr(top5, expected)
            await asyncio.to_thread(
                eval_repository.insert_run,
                int(case["id"]),
                top5,
                recall,
                mrr,
                latency,
                "hybrid-rrf-rerank",
            )
            return {"caseId": case["id"], "top5": top5, "recallAt5": recall, "mrr": mrr}

        results = await asyncio.gather(*(worker(case) for case in cases))
        return {
            "runCount": len(results),
            "model": "hybrid-rrf-rerank",
            "results": results,
            "report": await asyncio.to_thread(self.report),
        }

    def report(self) -> dict[str, Any]:
        summary = eval_repository.latest_report() or {
            "case_count": 0,
            "recall_at5": 0,
            "mrr": 0,
            "avg_latency_ms": 0,
        }
        return {
            "caseCount": int(summary["case_count"]),
            "recallAt5": float(summary["recall_at5"]),
            "mrr": float(summary["mrr"]),
            "avgLatencyMs": int(summary["avg_latency_ms"]),
            "categories": eval_repository.category_report(),
        }


def _product_ids(evidence: list[dict[str, Any]]) -> list[int]:
    ids: list[int] = []
    for item in evidence:
        product_id = item.get("productId")
        if product_id and int(product_id) not in ids:
            ids.append(int(product_id))
    return ids[:5]


def _recall(top5: list[int], expected: list[int]) -> float:
    if not expected:
        return 1.0 if not top5 else 0.0
    hits = len(set(top5) & set(expected))
    return hits / len(expected)


def _mrr(top5: list[int], expected: list[int]) -> float:
    if not expected:
        return 1.0 if not top5 else 0.0
    for rank, product_id in enumerate(top5, start=1):
        if product_id in expected:
            return 1.0 / rank
    return 0.0


eval_service = EvalService()
