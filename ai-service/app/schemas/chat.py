"""对话相关模型。"""

from pydantic import Field

from app.schemas.common import CamelModel


class AiChatRequest(CamelModel):
    """智能选型对话入参，对应 schema.md 的 AiChatReq。"""

    conversation_id: int | None = None
    customer_id: int | None = None
    message: str = Field(min_length=1, max_length=2000)


class FeedbackRequest(CamelModel):
    """消息点赞/点踩。"""

    feedback: int = Field(ge=-1, le=1)
    reason: str | None = Field(default=None, max_length=255)
