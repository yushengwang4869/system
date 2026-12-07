"""意图解析与方案校验单测。"""

from __future__ import annotations

import asyncio

import pytest

from app.graph.intent import parse_intent, rule_intent
from app.graph.nodes import compose_plan
from app.graph.validator import validate_plan


def test_rule_intent_extracts_people_and_budget() -> None:
    intent = rule_intent("200人支队，预算50万，要体能考核和理论考试")
    assert intent.people == 200
    assert intent.budget is not None
    assert float(intent.budget) == 500000
    assert "体能" in intent.requirements
    assert not intent.need_clarify


def test_rule_intent_needs_clarify() -> None:
    assert rule_intent("你好").need_clarify


@pytest.mark.asyncio
async def test_parse_intent_fast_path_skips_llm(monkeypatch) -> None:
    def fail_client():
        raise AssertionError("明确需求不应调用 LLM")

    monkeypatch.setattr("app.graph.intent.get_llm_client", fail_client)
    intent = await parse_intent("需要体能考核设备")
    assert "体能" in intent.requirements
    assert not intent.need_clarify


@pytest.mark.asyncio
async def test_compose_emits_grounded_delta_before_plan(monkeypatch) -> None:
    events = []

    async def emit(event, data):
        events.append((event, data))

    async def fake_plan(state, context):
        assert [event for event, _ in events] == ["stage", "delta"]
        assert "考核系统" in events[-1][1]["text"]
        return [{"product_id": 1001, "qty": 1, "reason": "匹配需求"}], []

    monkeypatch.setattr(compose_plan, "_generate_plan", fake_plan)
    result = await compose_plan.compose_plan_node(
        {
            "message": "需要体能考核设备",
            "candidates": [{"productId": 1001, "title": "考核系统", "content": "体能考核"}],
            "emit": emit,
        }
    )
    assert "考核系统" in result["reply"]
    assert result["raw_items"][0]["product_id"] == 1001


@pytest.mark.asyncio
async def test_compose_plan_timeout_uses_rule_fallback(monkeypatch) -> None:
    async def slow_plan(state, context):
        await asyncio.sleep(1)
        return [], []

    monkeypatch.setattr(compose_plan, "_generate_plan", slow_plan)
    monkeypatch.setattr(compose_plan, "PLAN_TIMEOUT_SECONDS", 0.001)
    result = await compose_plan.compose_plan_node(
        {
            "message": "需要体能考核设备",
            "candidates": [{"productId": 1001, "title": "考核系统", "content": "体能考核"}],
        }
    )
    assert result["raw_items"] == []
    assert "考核系统" in result["reply"]


def _products() -> dict[int, dict]:
    return {
        1001: {"id": 1001, "name": "考核系统", "base_price": 100, "min_qty": 2, "max_qty": 10},
        1002: {"id": 1002, "name": "训练设备", "base_price": 50, "min_qty": 1, "max_qty": None},
    }


def test_validate_filters_unknown_product() -> None:
    candidates = [{"productId": 1001}, {"productId": 1002}]
    plan = validate_plan(
        [{"product_id": 9999, "qty": 1}, {"product_id": 1001, "qty": 3}],
        candidates,
        {},
        products=_products(),
        tiers={},
    )
    assert [item["productId"] for item in plan["items"]] == [1001]
    assert plan["totalAmount"] == 300.0
    assert any("不在本次检索结果" in text for text in plan["suggestions"])


def test_validate_clamps_qty_and_budget() -> None:
    plan = validate_plan(
        [{"product_id": 1001, "qty": 1}],
        [{"productId": 1001}],
        {"budget": 100},
        products=_products(),
        tiers={},
    )
    item = plan["items"][0]
    assert item["qty"] == 2
    assert plan["totalAmount"] == 200.0
    assert any("超出预算" in text for text in plan["suggestions"])


def test_validate_uses_price_tier() -> None:
    plan = validate_plan(
        [{"product_id": 1002, "qty": 10}],
        [{"productId": 1002}],
        {},
        products=_products(),
        tiers={1002: [{"min_qty": 10, "max_qty": None, "price": 45}]},
    )
    assert plan["items"][0]["unitPrice"] == 45.0
    assert plan["totalAmount"] == 450.0


def test_validate_drops_false_budget_claim() -> None:
    plan = validate_plan(
        [{"product_id": 1001, "qty": 2}],
        [{"productId": 1001}],
        {"budget": 500},
        ["当前方案总价 ¥200，超出 ¥500 元预算。", "若预算不足，可减少数量。"],
        products=_products(),
        tiers={},
    )
    assert not any("当前方案总价" in text for text in plan["suggestions"])
    assert any("若预算不足" in text for text in plan["suggestions"])


def test_validate_falls_back_when_all_invalid() -> None:
    plan = validate_plan(
        [{"product_id": 9999, "qty": 1}],
        [{"productId": 1001}],
        {},
        products=_products(),
        tiers={},
    )
    assert plan["ruleBased"] is True
    assert plan["items"][0]["productId"] == 1001
