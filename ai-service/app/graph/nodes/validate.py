"""方案校验节点。"""

from __future__ import annotations

from typing import Any

from app.graph.plan_builder import fallback_reply
from app.graph.state import ChatState
from app.graph.validator import validate_plan


async def validate_node(state: ChatState) -> dict[str, Any]:
    """校验商品引用与数量范围，价格从数据库回填。"""
    emit = state.get("emit")
    if emit:
        await emit("stage", {"stage": "validate", "text": "正在校验方案与价格..."})
    candidates = state.get("candidates") or []
    plan = validate_plan(
        state.get("raw_items") or [],
        candidates,
        state.get("intent") or {},
        state.get("raw_suggestions") or [],
    )
    reply = state.get("reply") or fallback_reply(plan["items"], candidates)
    return {"plan": plan, "reply": reply}
