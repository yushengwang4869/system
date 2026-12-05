"""评测模型。"""

from app.schemas.common import CamelModel


class EvalReport(CamelModel):
    """评测报告，对应 schema.md 的 EvalReportVO。"""

    case_count: int
    recall_at5: float
    mrr: float
    avg_latency_ms: int
