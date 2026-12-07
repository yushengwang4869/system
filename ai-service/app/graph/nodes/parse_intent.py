"""意图解析节点。"""

from __future__ import annotations

from typing import Any

from app.graph.intent import parse_intent
from app.graph.state import ChatState


async def parse_intent_node(state: ChatState) -> dict[str, Any]:
    """从自然语言中提取场景、人数、预算等槽位。"""
    emit = state.get("emit")
    if emit:
        await emit("stage", {"stage": "parse", "text": "正在理解您的需求..."})
    intent = await parse_intent(state.get("message", ""), state.get("history"))
    return {"intent": intent.to_dict()}
