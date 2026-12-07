"""LangGraph 对话状态定义。"""

from __future__ import annotations

from typing import Any, TypedDict


class ChatState(TypedDict, total=False):
    """节点间传递的状态，emit 用于向 SSE 队列推送事件。"""

    conversation_id: int | None
    customer_id: int | None
    user_id: int
    message: str
    emit: Any
    intent: dict[str, Any]
    history: list[dict[str, str]]
    need_clarify: bool
    clarification: str
    candidates: list[dict[str, Any]]
    raw_items: list[dict[str, Any]]
    raw_suggestions: list[str]
    reply: str
    plan: dict[str, Any]
    error: str | None
