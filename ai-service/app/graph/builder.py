"""LangGraph 图构建：parse -> clarify -> retrieve -> compose -> validate。"""

from __future__ import annotations

from langgraph.graph import END, StateGraph

from app.graph.nodes.clarify import clarify_node
from app.graph.nodes.compose_plan import compose_plan_node
from app.graph.nodes.parse_intent import parse_intent_node
from app.graph.nodes.retrieve import retrieve_node
from app.graph.nodes.validate import validate_node
from app.graph.state import ChatState


def _after_clarify(state: ChatState) -> str:
    return "end" if state.get("need_clarify") else "retrieve"


def build_graph():
    """编译对话图，节点名与 tech.md 保持一致。"""
    graph = StateGraph(ChatState)
    graph.add_node("parse", parse_intent_node)
    graph.add_node("clarify", clarify_node)
    graph.add_node("retrieve", retrieve_node)
    graph.add_node("compose", compose_plan_node)
    graph.add_node("validate", validate_node)
    graph.set_entry_point("parse")
    graph.add_edge("parse", "clarify")
    graph.add_conditional_edges("clarify", _after_clarify, {"end": END, "retrieve": "retrieve"})
    graph.add_edge("retrieve", "compose")
    graph.add_edge("compose", "validate")
    graph.add_edge("validate", END)
    return graph.compile()


_graph = None


def get_graph():
    """进程内复用编译后的图。"""
    global _graph
    if _graph is None:
        _graph = build_graph()
    return _graph
