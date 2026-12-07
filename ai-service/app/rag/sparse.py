"""BM25 稀疏检索，按分块内容建立进程内索引。"""

from __future__ import annotations

import logging
import threading
from typing import Any

import jieba
from rank_bm25 import BM25Okapi

from app.repository import kb_repository

logger = logging.getLogger(__name__)

STOPWORDS = {
    "的",
    "了",
    "和",
    "与",
    "或",
    "是",
    "在",
    "有",
    "要",
    "我",
    "你",
    "他",
    "她",
    "它",
    "请",
    "一个",
    "一套",
    "需要",
    "进行",
}


def tokenize(text: str) -> list[str]:
    """中文分词并过滤停用词与单字符号。"""
    words = [word.strip().lower() for word in jieba.lcut(text or "")]
    return [word for word in words if word and word not in STOPWORDS]


class Bm25Index:
    """对全量分块构建 BM25，数据变化时按指纹重建。"""

    def __init__(self) -> None:
        self._lock = threading.Lock()
        self._fingerprint = ""
        self._rows: list[dict[str, Any]] = []
        self._matrix: BM25Okapi | None = None

    def _ensure(self) -> None:
        rows = kb_repository.list_chunks()
        fingerprint = f"{len(rows)}:{rows[-1]['id'] if rows else 0}"
        if fingerprint == self._fingerprint and self._matrix is not None:
            return
        with self._lock:
            if fingerprint == self._fingerprint and self._matrix is not None:
                return
            self._rows = rows
            corpus = [tokenize(row["content"]) for row in rows]
            self._matrix = BM25Okapi(corpus) if corpus else None
            self._fingerprint = fingerprint

    def search(self, query: str, top_k: int) -> list[tuple[int, float]]:
        """返回 (分块 ID, 分数) 列表。"""
        self._ensure()
        tokens = tokenize(query)
        if not tokens or self._matrix is None or not self._rows:
            return []
        scores = self._matrix.get_scores(tokens)
        ranked = sorted(enumerate(scores), key=lambda pair: pair[1], reverse=True)
        return [
            (int(self._rows[index]["id"]), float(score)) for index, score in ranked if score > 0
        ][:top_k]

    def invalidate(self) -> None:
        """知识库变更后强制下次重建。"""
        self._fingerprint = ""


bm25_index = Bm25Index()
