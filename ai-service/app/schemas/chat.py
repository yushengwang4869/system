"""对话相关模型。"""

from pydantic import Field

from app.schemas.common import CamelModel


class AiChatRequest(CamelModel):
    """智能选型对话入参，对应 schema.md 的 AiChatReq。"""

    conversation_id: int | None = None
    customer_id: int | None = None
    message: str = Field(min_length=1, max_length=2000)
