"""意图槽位解析：优先 LLM，失败退回关键词规则。"""

from __future__ import annotations

import re
from dataclasses import dataclass, field
from decimal import Decimal

from app.clients.base import AiClientError
from app.clients.llm import get_llm_client
from app.graph.prompts import INTENT_SYSTEM
from app.graph.utils import as_decimal, as_int, as_str_list, extract_json

KEYWORDS = [
    "体能",
    "理论",
    "考核",
    "考试",
    "训练",
    "救援",
    "应急",
    "指挥",
    "模拟",
    "VR",
    "数据分析",
    "视频",
    "监控",
    "装备",
    "系统",
    "平台",
]
NUMBER_PATTERN = re.compile(r"(\d+(?:\.\d+)?)\s*(万|w|W)?")
PEOPLE_PATTERN = re.compile(r"(\d+)\s*(?:人|名|位|支队的?人)")


@dataclass
class Intent:
    """用户需求槽位。"""

    scene: str = ""
    people: int | None = None
    budget: Decimal | None = None
    requirements: list[str] = field(default_factory=list)
    categories: list[str] = field(default_factory=list)
    keywords: list[str] = field(default_factory=list)

    @property
    def need_clarify(self) -> bool:
        return not self.keywords and not self.requirements and not self.categories

    def to_dict(self) -> dict[str, object]:
        """转换为可写入证据 JSON 的结构。"""
        return {
            "scene": self.scene,
            "people": self.people,
            "budget": float(self.budget) if self.budget is not None else None,
            "requirements": self.requirements,
            "categories": self.categories,
            "keywords": self.keywords,
        }

    @classmethod
    def from_dict(cls, data: dict[str, object]) -> Intent:
        budget = data.get("budget")
        return cls(
            scene=str(data.get("scene") or ""),
            people=as_int(data.get("people")),
            budget=Decimal(str(budget)) if budget not in (None, "") else None,
            requirements=as_str_list(data.get("requirements")),
            categories=as_str_list(data.get("categories")),
            keywords=as_str_list(data.get("keywords")),
        )


def rule_intent(message: str) -> Intent:
    """规则兜底：人数、预算与关键词。"""
    text = message or ""
    people_match = PEOPLE_PATTERN.search(text)
    budget = _find_budget(text)
    keywords = [word for word in KEYWORDS if word.lower() in text.lower()]
    requirement_words = {"体能", "理论", "考核", "考试", "训练", "数据分析", "VR"}
    requirements = [word for word in keywords if word in requirement_words]
    return Intent(
        scene=text[:32],
        people=int(people_match.group(1)) if people_match else None,
        budget=budget,
        requirements=requirements,
        categories=[],
        keywords=keywords,
    )


def _find_budget(text: str) -> Decimal | None:
    for match in NUMBER_PATTERN.finditer(text):
        window = text[max(0, match.start() - 2) : match.end() + 2]
        if "预算" not in window and "万" not in match.group(0):
            continue
        value = Decimal(match.group(1))
        if match.group(2):
            value *= Decimal("10000")
        return value
    return None


def merge_intent(primary: Intent, fallback: Intent) -> Intent:
    """LLM 结果缺字段时用规则结果补齐。"""
    return Intent(
        scene=primary.scene or fallback.scene,
        people=primary.people if primary.people is not None else fallback.people,
        budget=primary.budget if primary.budget is not None else fallback.budget,
        requirements=primary.requirements or fallback.requirements,
        categories=primary.categories or fallback.categories,
        keywords=primary.keywords or fallback.keywords,
    )


async def parse_intent(message: str, history: list[dict[str, str]] | None = None) -> Intent:
    """明确需求直接规则解析；模糊需求使用 LLM，失败退回规则。"""
    fallback = rule_intent(message)
    if not fallback.need_clarify:
        return fallback
    try:
        client = get_llm_client()
        messages = [{"role": "system", "content": INTENT_SYSTEM}]
        messages.extend(history or [])
        messages.append({"role": "user", "content": message})
        raw = await client.chat(messages, max_tokens=400)
        body = extract_json(raw)
        if not body:
            return fallback
        primary = Intent(
            scene=str(body.get("scene") or ""),
            people=as_int(body.get("people")),
            budget=as_decimal(body.get("budget")),
            requirements=as_str_list(body.get("requirements")),
            categories=as_str_list(body.get("categories")),
            keywords=as_str_list(body.get("keywords")),
        )
        return merge_intent(primary, fallback)
    except AiClientError:
        return fallback
