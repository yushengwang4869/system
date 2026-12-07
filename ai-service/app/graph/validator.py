"""方案校验与价格回填。

AI 只引用检索命中的商品；数量按商品上下限校正；单价取自数据库，
最终成交价仍由 Java 后端在加入报价时重算。
"""

from __future__ import annotations

from decimal import ROUND_HALF_UP, Decimal
from typing import Any

from app.graph.plan_builder import fallback_items
from app.repository import kb_repository

CENT = Decimal("0.01")


def validate_plan(
    raw_items: list[dict[str, Any]],
    candidates: list[dict[str, Any]],
    intent: dict[str, Any],
    raw_suggestions: list[str] | None = None,
    products: dict[int, dict[str, Any]] | None = None,
    tiers: dict[int, list[dict[str, Any]]] | None = None,
) -> dict[str, Any]:
    """输出可直接下发前端的方案，非法商品与越界数量会被修正。"""
    candidate_ids = {int(item["productId"]) for item in candidates if item.get("productId")}
    allowed_ids = sorted(candidate_ids)
    if products is None:
        products = kb_repository.get_products_by_ids(allowed_ids)
    if tiers is None:
        tiers = kb_repository.list_price_tiers(list(products))
    allowed = {
        product_id: row
        for product_id, row in products.items()
        if product_id in candidate_ids and not row.get("deleted")
    }

    suggestions: list[str] = list(raw_suggestions or [])[:3]
    items: list[dict[str, Any]] = []
    skipped = 0
    seen: set[int] = set()
    for raw in raw_items:
        product_id = int(raw.get("product_id") or 0)
        if product_id not in allowed or product_id in seen:
            skipped += 1
            continue
        seen.add(product_id)
        item = _build_item(allowed[product_id], tiers.get(product_id, []), raw, suggestions)
        if item:
            items.append(item)

    rule_based = False
    if not items and allowed:
        items = _fallback(allowed, tiers, suggestions)
        rule_based = True
    total = sum((Decimal(str(item["subtotal"])) for item in items), Decimal("0"))
    total = total.quantize(CENT, rounding=ROUND_HALF_UP)
    _budget_hint(total, intent.get("budget"), suggestions)
    _drop_false_budget_claims(suggestions, total, intent.get("budget"))
    if skipped:
        suggestions.insert(0, "部分推荐商品不在本次检索结果内，已自动过滤。")
    return {
        "items": items,
        "totalAmount": float(total),
        "suggestions": suggestions[:5],
        "ruleBased": rule_based,
    }


def _build_item(
    product: dict[str, Any],
    tiers: list[dict[str, Any]],
    raw: dict[str, Any],
    suggestions: list[str],
) -> dict[str, Any] | None:
    min_qty = max(int(product.get("min_qty") or 1), 1)
    max_qty = product.get("max_qty")
    qty = max(int(raw.get("qty") or min_qty), 1)
    if qty < min_qty:
        qty = min_qty
        suggestions.append(f"商品「{product['name']}」数量已调整为最小起订量 {min_qty}。")
    if max_qty and qty > int(max_qty):
        qty = int(max_qty)
        suggestions.append(f"商品「{product['name']}」数量已调整为最大购买量 {max_qty}。")
    unit_price = _resolve_price(product, tiers, qty)
    subtotal = (unit_price * qty).quantize(CENT, rounding=ROUND_HALF_UP)
    return {
        "productId": int(product["id"]),
        "productName": str(product.get("name") or ""),
        "qty": qty,
        "unitPrice": float(unit_price),
        "subtotal": float(subtotal),
        "reason": str(raw.get("reason") or "")[:200],
    }


def _resolve_price(product: dict[str, Any], tiers: list[dict[str, Any]], qty: int) -> Decimal:
    for tier in tiers:
        low = int(tier.get("min_qty") or 0)
        high = tier.get("max_qty")
        if qty >= low and (high is None or qty <= int(high)):
            return Decimal(str(tier["price"]))
    return Decimal(str(product.get("base_price") or 0))


def _fallback(
    allowed: dict[int, dict[str, Any]],
    tiers: dict[int, list[dict[str, Any]]],
    suggestions: list[str],
) -> list[dict[str, Any]]:
    candidates = [{"productId": product_id} for product_id in allowed]
    items = []
    for raw in fallback_items(candidates):
        product = allowed[raw["product_id"]]
        item = _build_item(product, tiers.get(raw["product_id"], []), raw, suggestions)
        if item:
            items.append(item)
    return items


def _budget_hint(total: Decimal, budget: Any, suggestions: list[str]) -> None:
    if budget in (None, "") or total <= 0:
        return
    limit = Decimal(str(budget))
    if total > limit:
        suggestions.append(
            f"当前方案合计 ¥{total} 超出预算 ¥{limit}，"
            "建议减少非核心商品数量或替换为相近的低价商品。"
        )


def _drop_false_budget_claims(suggestions: list[str], total: Decimal, budget: Any) -> None:
    """方案未超预算时，过滤模型编造的“当前方案超预算”说明。"""
    if budget in (None, "") or total > Decimal(str(budget)):
        return
    markers = ("当前方案", "方案总价", "合计")
    conflicts = ("超出", "超过")
    suggestions[:] = [
        text
        for text in suggestions
        if not (
            any(marker in text for marker in markers) and any(word in text for word in conflicts)
        )
    ]
