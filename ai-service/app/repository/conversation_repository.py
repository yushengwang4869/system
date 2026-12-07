"""AI 会话与消息、bad case 数据访问。"""

from __future__ import annotations

import json
from typing import Any

from app.repository.base import execute, query_all, query_one


def create_conversation(user_id: int, customer_id: int | None, title: str) -> int:
    return execute(
        "INSERT INTO ai_conversation (user_id, customer_id, title) VALUES (%s, %s, %s)",
        (user_id, customer_id, title[:128]),
    )


def touch_conversation(conversation_id: int) -> None:
    execute(
        "UPDATE ai_conversation SET updated_at = NOW() WHERE id = %s",
        (conversation_id,),
    )


def get_conversation(conversation_id: int) -> dict[str, Any] | None:
    return query_one("SELECT * FROM ai_conversation WHERE id = %s", (conversation_id,))


def list_conversations(user_id: int, page: int, size: int) -> tuple[list[dict[str, Any]], int]:
    rows = query_all(
        """
        SELECT c.*, (
            SELECT m.content FROM ai_message m
            WHERE m.conversation_id = c.id ORDER BY m.id DESC LIMIT 1
        ) AS last_message
        FROM ai_conversation c
        WHERE c.user_id = %s AND c.status = 'ACTIVE'
        ORDER BY c.updated_at DESC, c.id DESC
        LIMIT %s OFFSET %s
        """,
        (user_id, size, (page - 1) * size),
    )
    total = query_one(
        "SELECT COUNT(*) AS total FROM ai_conversation WHERE user_id = %s AND status = 'ACTIVE'",
        (user_id,),
    )
    return rows, int((total or {}).get("total", 0))


def list_messages(conversation_id: int) -> list[dict[str, Any]]:
    rows = query_all(
        "SELECT * FROM ai_message WHERE conversation_id = %s ORDER BY id ASC",
        (conversation_id,),
    )
    for row in rows:
        row["evidence"] = _loads(row.get("evidence"))
    return rows


def list_recent_messages(conversation_id: int, limit: int = 6) -> list[dict[str, Any]]:
    """取最近若干条消息用于多轮上下文。"""
    rows = query_all(
        """
        SELECT role, content FROM ai_message
        WHERE conversation_id = %s AND (role = 'user' OR stage = 'done')
        ORDER BY id DESC LIMIT %s
        """,
        (conversation_id, limit),
    )
    return list(reversed(rows))


def add_message(
    conversation_id: int,
    role: str,
    content: str,
    stage: str | None = None,
    evidence: dict[str, Any] | None = None,
) -> int:
    message_id = execute(
        """
        INSERT INTO ai_message (conversation_id, role, content, stage, evidence)
        VALUES (%s, %s, %s, %s, %s)
        """,
        (
            conversation_id,
            role,
            content,
            stage,
            json.dumps(evidence, ensure_ascii=False) if evidence is not None else None,
        ),
    )
    touch_conversation(conversation_id)
    return message_id


def get_message_with_owner(message_id: int) -> dict[str, Any] | None:
    return query_one(
        """
        SELECT m.*, c.user_id AS owner_id
        FROM ai_message m
        JOIN ai_conversation c ON c.id = m.conversation_id
        WHERE m.id = %s
        """,
        (message_id,),
    )


def update_feedback(message_id: int, feedback: int, reason: str | None) -> None:
    execute(
        "UPDATE ai_message SET feedback = %s, feedback_reason = %s WHERE id = %s",
        (feedback, reason, message_id),
    )


def create_bad_case(message_id: int, conversation_id: int, reason: str) -> int:
    return execute(
        """
        INSERT INTO ai_bad_case (message_id, conversation_id, reason, status)
        VALUES (%s, %s, %s, 'OPEN')
        """,
        (message_id, conversation_id, reason[:255]),
    )


def list_bad_cases(status: str | None, page: int, size: int) -> tuple[list[dict[str, Any]], int]:
    where = "WHERE status = %s" if status else ""
    params: tuple[Any, ...] = (status,) if status else ()
    rows = query_all(
        f"""
        SELECT * FROM ai_bad_case {where}
        ORDER BY created_at DESC, id DESC LIMIT %s OFFSET %s
        """,
        (*params, size, (page - 1) * size),
    )
    total = query_one(f"SELECT COUNT(*) AS total FROM ai_bad_case {where}", params)
    return rows, int((total or {}).get("total", 0))


def get_bad_case(bad_case_id: int) -> dict[str, Any] | None:
    return query_one("SELECT * FROM ai_bad_case WHERE id = %s", (bad_case_id,))


def update_bad_case(bad_case_id: int, status: str, resolution: str | None, handler_id: int) -> None:
    execute(
        """
        UPDATE ai_bad_case
        SET status = %s, resolution = %s, handler_id = %s, updated_at = NOW()
        WHERE id = %s
        """,
        (status, resolution, handler_id, bad_case_id),
    )


def _loads(value: Any) -> Any:
    if not value:
        return None
    if isinstance(value, dict | list):
        return value
    try:
        return json.loads(value)
    except (TypeError, json.JSONDecodeError):
        return None
