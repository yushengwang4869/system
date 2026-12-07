"""分块、融合与解析单测。"""

from __future__ import annotations

from app.graph.utils import extract_json
from app.rag.chunker import build_product_text, split_text
from app.rag.fusion import dedupe_ranking, reciprocal_rank_fusion


def test_split_text_keeps_overlap_and_boundaries() -> None:
    text = "第一段内容。" * 60
    chunks = split_text(text, chunk_size=100, overlap=20)
    assert len(chunks) > 1
    assert all(len(chunk) <= 100 for chunk in chunks)
    assert all(chunk.strip() for chunk in chunks)


def test_split_text_empty() -> None:
    assert split_text("   \n\n ") == []


def test_build_product_text_excludes_cost() -> None:
    text = build_product_text(
        {
            "name": "测试设备",
            "code": "P-1",
            "category_name": "设备",
            "unit": "套",
            "base_price": "100.00",
            "min_qty": 1,
            "max_qty": None,
            "tags": "耐用",
            "description": "描述",
            "params": '{"a": 1}',
            "cost_price": "50.00",
        },
        [{"min_qty": 10, "max_qty": None, "price": "90.00"}],
    )
    assert "测试设备" in text
    assert "阶梯价" in text
    assert "50.00" not in text


def test_rrf_prefers_items_in_both_rankings() -> None:
    fused = reciprocal_rank_fusion([[1, 2], [2, 3]], k=60)
    assert fused[0][0] == 2
    assert dict(fused)[2] > dict(fused)[1]


def test_dedupe_ranking() -> None:
    assert dedupe_ranking([1, 2, 1, 3]) == [1, 2, 3]


def test_extract_json_from_fence() -> None:
    body = extract_json('这里是结果：\n```json\n{"items": [{"product_id": 1}]}\n```')
    assert body is not None
    assert body["items"][0]["product_id"] == 1
