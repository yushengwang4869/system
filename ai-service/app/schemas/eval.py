"""评测与 bad case 模型。"""

from pydantic import Field

from app.schemas.common import CamelModel


class EvalReport(CamelModel):
    """评测报告，对应 schema.md 的 EvalReportVO。"""

    case_count: int
    recall_at5: float
    mrr: float
    avg_latency_ms: int


class EvalRunRequest(CamelModel):
    """指定用例运行评测，为空表示全量。"""

    case_ids: list[int] | None = None


class BadCaseUpdateRequest(CamelModel):
    """bad case 处理结果。"""

    status: str = Field(pattern="^(OPEN|PROCESSING|RESOLVED|IGNORED)$")
    resolution: str | None = Field(default=None, max_length=512)
