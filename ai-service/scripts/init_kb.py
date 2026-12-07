"""知识库初始化脚本：建集合、索引商品库并写入 60 条评测集。"""

from __future__ import annotations

import asyncio
import json
import logging
from pathlib import Path

from app.core.config import get_settings
from app.rag.indexer import qdrant_indexer
from app.repository import eval_repository
from app.services.kb_service import kb_service

logger = logging.getLogger(__name__)
DATA_FILE = Path(__file__).resolve().parents[1] / "data" / "eval_cases.json"
EXPECTED_CASES = 60


def seed_eval_cases() -> int:
    """评测集为空时写入种子用例，避免重复插入。"""
    existing = eval_repository.count_cases()
    if existing >= EXPECTED_CASES:
        logger.info("评测集已存在 %s 条，跳过", existing)
        return 0
    payload = json.loads(DATA_FILE.read_text(encoding="utf-8"))
    inserted = 0
    for item in payload:
        eval_repository.insert_case(
            item["query"],
            [int(value) for value in item["expectedProductIds"]],
            item["category"],
            item.get("difficulty", "MEDIUM"),
        )
        inserted += 1
    logger.info("已写入评测用例 %s 条", inserted)
    return inserted


async def main() -> None:
    logging.basicConfig(level=get_settings().log_level)
    qdrant_indexer.ensure_collection()
    await kb_service.rebuild_all(1)
    seed_eval_cases()
    logger.info("知识库初始化完成")


if __name__ == "__main__":
    asyncio.run(main())
