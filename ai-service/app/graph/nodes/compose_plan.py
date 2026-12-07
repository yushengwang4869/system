"""方案组装节点：并行生成说明文字与结构化方案。"""

from __future__ import annotations

import asyncio
import logging
from typing import Any

from app.clients.base import AiClientError
from app.clients.llm import get_llm_client
from app.graph.plan_builder import build_context, fallback_reply, parse_plan
from app.graph.prompts import PLAN_SYSTEM, REPLY_SYSTEM
from app.graph.state import ChatState

logger = logging.getLogger(__name__)


async def compose_plan_node(state: ChatState) -> dict[str, Any]:
    """生成可解释文字与原始方案条目，不计算最终成交价。"""
    emit = state.get("emit")
    candidates = state.get("candidates") or []
    if emit:
        await emit("stage", {"stage": "compose", "text": "正在生成方案..."})
    if not candidates:
        reply = fallback_reply([], [])
        if emit:
            await emit("delta", {"text": reply})
        return {"reply": reply, "raw_items": [], "raw_suggestions": []}

    context = build_context(candidates)
    reply_task = asyncio.create_task(_stream_reply(state, context))
    plan_task = asyncio.create_task(_generate_plan(state, context))
    reply, (items, suggestions) = await asyncio.gather(reply_task, plan_task)
    if not reply:
        reply = fallback_reply(items, candidates)
        if emit:
            await emit("delta", {"text": reply})
    return {"reply": reply, "raw_items": items, "raw_suggestions": suggestions}


async def _stream_reply(state: ChatState, context: str) -> str:
    emit = state.get("emit")
    messages = _reply_messages(state, context)
    pieces: list[str] = []
    try:
        async for chunk in get_llm_client().stream_chat(messages):
            pieces.append(chunk)
            if emit:
                await emit("delta", {"text": chunk})
    except AiClientError as exc:
        logger.warning("方案说明流式生成失败: %s", exc)
        if pieces and emit:
            return "".join(pieces)
        return ""
    except Exception as exc:  # noqa: BLE001 - 流中断时保留已有内容
        logger.warning("方案说明流异常: %s", exc)
    return "".join(pieces).strip()


async def _generate_plan(state: ChatState, context: str) -> tuple[list[dict[str, Any]], list[str]]:
    try:
        raw = await get_llm_client().chat(_plan_messages(state, context), max_tokens=800)
        return parse_plan(raw)
    except AiClientError as exc:
        logger.warning("结构化方案生成失败: %s", exc)
        return [], []


def _reply_messages(state: ChatState, context: str) -> list[dict[str, str]]:
    intent = state.get("intent") or {}
    user = f"用户需求：{state.get('message', '')}\n" f"槽位：{intent}\n\n检索资料：\n{context}"
    return [
        {"role": "system", "content": REPLY_SYSTEM},
        *(state.get("history") or []),
        {"role": "user", "content": user},
    ]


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
