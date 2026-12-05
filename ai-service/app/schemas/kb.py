"""知识库模型。"""

from app.schemas.common import CamelModel


class KbDoc(CamelModel):
    """知识库文档，对应 schema.md 的 KbDocVO。"""

    id: int
    title: str
    source_type: str
    status: str
    chunk_count: int = 0
    error_msg: str | None = None
