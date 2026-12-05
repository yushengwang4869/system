"""LangGraph 对话状态定义。"""

from typing import TypedDict


class ChatState(TypedDict, total=False):
    """节点间传递的状态，具体字段随 T53 编排补充。"""

    conversation_id: int | None
    customer_id: int | None
    message: str
    intent: dict[str, object]
    candidates: list[dict[str, object]]
    plan: dict[str, object]
    error: str | None
