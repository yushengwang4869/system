"""检索节点。"""

from __future__ import annotations

from typing import Any

from app.graph.state import ChatState
from app.rag.retriever import get_retriever


async def retrieve_node(state: ChatState) -> dict[str, Any]:
    """调用混合检索获取候选商品与证据。"""
    emit = state.get("emit")
    if emit:
        await emit("stage", {"stage": "retrieve", "text": "正在检索商品库..."})
    candidates = await get_retriever().retrieve(state.get("message", ""))
    return {"candidates": candidates}
