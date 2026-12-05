"""AI 选型方案模型。"""

from decimal import Decimal

from pydantic import Field

from app.schemas.common import CamelModel


class PlanItem(CamelModel):
    """方案明细，只引用检索到的商品，最终价格由 Java 重算。"""

    product_id: int
    product_name: str
    qty: int = Field(ge=1, le=9999)
    unit_price: Decimal
    subtotal: Decimal
    reason: str = ""


class PlanResponse(CamelModel):
    """一份完整方案。"""

    conversation_id: int | None = None
    message_id: int | None = None
    items: list[PlanItem] = Field(default_factory=list)
    total_amount: Decimal = Decimal("0")
