"""方案上下文与 LLM 方案解析。"""

from __future__ import annotations

from typing import Any

from app.graph.utils import as_int, as_str_list, extract_json

MAX_CONTEXT_CHARS = 600


def build_context(candidates: list[dict[str, Any]]) -> str:
    """把检索证据压缩为提示词上下文，只保留必要字段。"""
    lines: list[str] = []
    for index, item in enumerate(candidates, start=1):
        content = str(item.get("content") or "")[:MAX_CONTEXT_CHARS]
        lines.append(
            f"[{index}] 商品ID={item.get('productId') or '无'}；"
            f"来源={item.get('sourceType') or ''}；标题={item.get('title') or ''}\n{content}"
        )
    return "\n\n".join(lines)


def parse_plan(text: str) -> tuple[list[dict[str, Any]], list[str]]:
    """解析模型输出，返回原始条目与建议。"""
    body = extract_json(text)
    if not body:
        return [], []
    items = body.get("items")
    parsed: list[dict[str, Any]] = []
    if isinstance(items, list):
        for item in items:
            if not isinstance(item, dict):
                continue
            product_id = as_int(item.get("product_id") or item.get("productId"))
            qty = as_int(item.get("qty"))
            if not product_id or not qty:
                continue
            parsed.append(
                {
                    "product_id": product_id,
                    "qty": qty,
                    "reason": str(item.get("reason") or "")[:200],
                }
            )
    return parsed, as_str_list(body.get("suggestions"))


def fallback_items(candidates: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """无可用 LLM 方案时，按检索顺序给出规则推荐。"""
    items: list[dict[str, Any]] = []
    seen: set[int] = set()
    for candidate in candidates:
        product_id = as_int(candidate.get("productId"))
        if not product_id or product_id in seen:
            continue
        seen.add(product_id)
        items.append(
            {
                "product_id": product_id,
                "qty": 1,
                "reason": "按检索相关度推荐，数量可调整",
            }
        )
        if len(items) >= 3:
            break
    return items


def fallback_reply(items: list[dict[str, Any]], candidates: list[dict[str, Any]]) -> str:
    """规则推荐的文字说明。"""
    if not candidates:
        return "当前商品库无匹配项，建议补充使用场景、人数或预算后再试。"
    if not items:
        return "已找到相关商品，但未能生成有效方案，请调整需求或手动筛选商品。"
    names = [str(candidate.get("title") or "") for candidate in candidates[:3]]
    joined = "、".join(name for name in names if name)
    return f"根据您的需求，优先推荐 {joined} 等商品，方案如下，可继续调整数量或预算。"
