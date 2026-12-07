"""文本清洗与分块。"""

from __future__ import annotations

import re
from typing import Any

from app.core.config import get_settings

BOUNDARY_CHARS = "\n。！？；.!?;"


def normalize_text(text: str) -> str:
    """压缩多余空白，保留段落换行。"""
    text = text.replace("\r\n", "\n").replace("\r", "\n")
    text = re.sub(r"[ \t]+", " ", text)
    text = re.sub(r"\n{3,}", "\n\n", text)
    return text.strip()


def split_text(text: str, chunk_size: int | None = None, overlap: int | None = None) -> list[str]:
    """按字符窗口切块，尽量在段落/句末断开并保留重叠。"""
    settings = get_settings()
    size = chunk_size or settings.kb_chunk_size
    shift = overlap if overlap is not None else settings.kb_chunk_overlap
    content = normalize_text(text)
    if not content:
        return []
    chunks: list[str] = []
    start = 0
    length = len(content)
    while start < length:
        end = min(start + size, length)
        if end < length:
            boundary = _find_boundary(content, start, end)
            if boundary > start:
                end = boundary
        piece = content[start:end].strip()
        if piece:
            chunks.append(piece)
        if end >= length:
            break
        start = max(end - shift, start + 1)
    return chunks


def _find_boundary(content: str, start: int, end: int) -> int:
    """在窗口后半段寻找最后一个断句点。"""
    floor = start + max(1, (end - start) // 2)
    for index in range(end - 1, floor - 1, -1):
        if content[index] in BOUNDARY_CHARS:
            return index + 1
    return end


def build_product_text(product: dict[str, Any], tiers: list[dict[str, Any]]) -> str:
    """把商品字段拼成可检索文本，不包含成本价。"""
    lines = [
        f"商品名称：{product.get('name', '')}",
        f"商品编码：{product.get('code', '')}",
        f"所属分类：{product.get('category_name') or '未分类'}",
        f"单位：{product.get('unit') or '套'}",
        f"基础价：{product.get('base_price')} 元",
        f"最小起订量：{product.get('min_qty')}",
        f"最大购买量：{product.get('max_qty') or '不限'}",
    ]
    if product.get("tags"):
        lines.append(f"卖点标签：{product['tags']}")
    if product.get("description"):
        lines.append(f"商品描述：{product['description']}")
    params = product.get("params")
    if params:
        lines.append(f"技术参数：{params}")
    if tiers:
        tier_text = "；".join(
            f"{tier['min_qty']}-{tier['max_qty'] or '以上'} 件 {tier['price']} 元/件"
            for tier in tiers
        )
        lines.append(f"阶梯价：{tier_text}")
    return "\n".join(lines)
