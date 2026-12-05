"""方案校验节点，T54 实现。"""

from app.graph.state import ChatState


def validate(state: ChatState) -> ChatState:
    """校验商品引用与数量范围，价格由 Java 后端重算。"""
    raise NotImplementedError("方案校验将在 T54 实现")
