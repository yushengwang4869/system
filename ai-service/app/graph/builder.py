"""LangGraph 图构建。

T53 接入 parse_intent -> clarify -> retrieve -> compose_plan -> validate。
"""

from collections.abc import Callable

from app.graph.state import ChatState


def build_graph() -> Callable[[ChatState], ChatState]:
    """构建对话编排图，当前为骨架。"""
    raise NotImplementedError("LangGraph 编排将在 T53 实现")
