"""方案组装节点：检索证据说明与 LLM 结构化方案。"""

from __future__ import annotations

import asyncio
import logging
from typing import Any

from app.clients.base import AiClientError
from app.clients.llm import get_llm_client
from app.graph.plan_builder import build_context, fallback_items, fallback_reply, parse_plan
from app.graph.prompts import PLAN_SYSTEM
from app.graph.state import ChatState

logger = logging.getLogger(__name__)

PLAN_TIMEOUT_SECONDS = 10


async def compose_plan_node(state: ChatState) -> dict[str, Any]:
    """立即说明真实检索结果，再生成原始方案条目。"""
    emit = state.get("emit")
    candidates = state.get("candidates") or []
    if emit:
        await emit("stage", {"stage": "compose", "text": "正在生成方案..."})
    if not candidates:
        reply = fallback_reply([], [])
        if emit:
            await emit("delta", {"text": reply})
        return {"reply": reply, "raw_items": [], "raw_suggestions": []}

    reply = fallback_reply(fallback_items(candidates), candidates)
    if emit:
        await emit("delta", {"text": reply})
    context = build_context(candidates)
    try:
        items, suggestions = await asyncio.wait_for(
            _generate_plan(state, context), timeout=PLAN_TIMEOUT_SECONDS
        )
    except TimeoutError:
        logger.warning("结构化方案生成超时，使用规则推荐")
        items, suggestions = [], []
    return {"reply": reply, "raw_items": items, "raw_suggestions": suggestions}


async def _generate_plan(state: ChatState, context: str) -> tuple[list[dict[str, Any]], list[str]]:
    try:
        raw = await get_llm_client().chat(_plan_messages(state, context), max_tokens=800)
        return parse_plan(raw)
    except AiClientError as exc:
        logger.warning("结构化方案生成失败: %s", exc)
        return [], []


def _plan_messages(state: ChatState, context: str) -> list[dict[str, str]]:
    intent = state.get("intent") or {}
    user = (
        f"用户需求：{state.get('message', '')}\n"
        f"预算：{intent.get('budget')}\n"
        f"人数：{intent.get('people')}\n"
        f"需求点：{intent.get('requirements')}\n\n检索资料：\n{context}"
    )
    return [
        {"role": "system", "content": PLAN_SYSTEM},
        *(state.get("history") or []),
        {"role": "user", "content": user},
    ]
