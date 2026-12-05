"""方案组装节点，T53 实现。"""

from app.graph.state import ChatState


def compose_plan(state: ChatState) -> ChatState:
    """根据候选商品生成结构化方案，不计算最终成交价。"""
    raise NotImplementedError("方案组装将在 T53 实现")
