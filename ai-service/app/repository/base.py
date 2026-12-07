"""MySQL 访问基础封装，AI 服务只读写 ai_* 表与只读商品/权限数据。"""

from __future__ import annotations

from collections.abc import Iterator
from contextlib import contextmanager
from typing import Any

import pymysql
from pymysql.cursors import DictCursor

from app.core.config import get_settings


@contextmanager
def connection() -> Iterator[pymysql.connections.Connection]:
    """每次操作独立连接，避免连接池与事务状态串联。"""
    config = get_settings().db_config
    conn = pymysql.connect(cursorclass=DictCursor, autocommit=False, **config)
    try:
        yield conn
    finally:
        conn.close()


def query_all(sql: str, params: tuple[Any, ...] = ()) -> list[dict[str, Any]]:
    with connection() as conn, conn.cursor() as cursor:
        cursor.execute(sql, params)
        return list(cursor.fetchall())


def query_one(sql: str, params: tuple[Any, ...] = ()) -> dict[str, Any] | None:
    rows = query_all(sql, params)
    return rows[0] if rows else None


def execute(sql: str, params: tuple[Any, ...] = ()) -> int:
    """执行写操作并返回自增主键。"""
    with connection() as conn, conn.cursor() as cursor:
        cursor.execute(sql, params)
        conn.commit()
        return int(cursor.lastrowid or 0)


def execute_many(sql: str, rows: list[tuple[Any, ...]]) -> int:
    if not rows:
        return 0
    with connection() as conn, conn.cursor() as cursor:
        affected = cursor.executemany(sql, rows)
        conn.commit()
        return int(affected)
