"""意图解析节点，T53 实现。"""

from app.graph.state import ChatState


def parse_intent(state: ChatState) -> ChatState:
    """从自然语言中提取场景、人数、预算等槽位。"""
    raise NotImplementedError("意图解析将在 T53 实现")
