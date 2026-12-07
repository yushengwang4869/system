"""澄清节点：信息不足时先追问。"""

from __future__ import annotations

from typing import Any

from app.graph.intent import Intent
from app.graph.state import ChatState

CLARIFY_TEXT = "请补充使用场景、预算或考核项目（如体能、理论），我再为您推荐合适的装备。"


async def clarify_node(state: ChatState) -> dict[str, Any]:
    """根据槽位完整度决定追问或继续检索。"""
    emit = state.get("emit")
    intent = Intent.from_dict(state.get("intent") or {})
    if intent.need_clarify:
        if emit:
            await emit("stage", {"stage": "clarify", "text": "需求信息较少，正在确认..."})
            await emit("delta", {"text": CLARIFY_TEXT})
        return {"need_clarify": True, "clarification": CLARIFY_TEXT, "reply": CLARIFY_TEXT}
    if emit:
        await emit("stage", {"stage": "clarify", "text": "已理解需求，开始检索商品库"})
    return {"need_clarify": False, "clarification": ""}
