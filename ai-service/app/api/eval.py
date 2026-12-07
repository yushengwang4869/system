"""评测报告、评测执行与 bad case 管理路由。"""

from __future__ import annotations

import asyncio

from fastapi import APIRouter, Body, Depends

from app.core.errors import ApiException, ok
from app.core.security import UserContext, require_permission, require_write_permission
from app.repository import conversation_repository
from app.schemas.eval import BadCaseUpdateRequest, EvalRunRequest
from app.services.eval_service import eval_service

router = APIRouter(tags=["eval"])


@router.get("/eval/report")
async def report(_: UserContext = Depends(require_permission("ai:eval"))) -> dict:
    """最近一次评测的聚合报告。"""
    return ok(await asyncio.to_thread(eval_service.report))


@router.post("/eval/run")
async def run_eval(
    payload: EvalRunRequest | None = Body(default=None),
    _: UserContext = Depends(require_write_permission("ai:eval")),
) -> dict:
    """执行评测集，返回逐条结果与聚合报告。"""
    case_ids = payload.case_ids if payload else None
    return ok(await eval_service.run(case_ids))


@router.get("/bad-cases")
async def list_bad_cases(
    status: str | None = None,
    page: int = 1,
    size: int = 10,
    _: UserContext = Depends(require_permission("ai:badcase")),
) -> dict:
    """bad case 列表。"""
    page = max(page, 1)
    size = min(max(size, 1), 100)
    rows, total = await asyncio.to_thread(
        conversation_repository.list_bad_cases, status, page, size
    )
    return ok(
        {
            "records": [_bad_case_vo(row) for row in rows],
            "total": total,
            "page": page,
            "size": size,
            "pages": (total + size - 1) // size if size > 0 else 0,
        }
    )


@router.put("/bad-cases/{bad_case_id}")
async def update_bad_case(
    bad_case_id: int,
    payload: BadCaseUpdateRequest,
    user: UserContext = Depends(require_write_permission("ai:badcase")),
) -> dict:
    """更新 bad case 状态与处理结果。"""
    existing = await asyncio.to_thread(conversation_repository.get_bad_case, bad_case_id)
    if not existing:
        raise ApiException(404, 40401, "bad case 不存在")
    await asyncio.to_thread(
        conversation_repository.update_bad_case,
        bad_case_id,
        payload.status,
        payload.resolution,
        user.user_id,
    )
    return ok(None)


def _bad_case_vo(row: dict) -> dict:
    return {
        "id": int(row["id"]),
        "messageId": int(row["message_id"]),
        "conversationId": int(row["conversation_id"]),
        "reason": row.get("reason", ""),
        "status": row.get("status", "OPEN"),
        "handlerId": row.get("handler_id"),
        "resolution": row.get("resolution"),
        "createdAt": _fmt(row.get("created_at")),
        "updatedAt": _fmt(row.get("updated_at")),
    }


def _fmt(value) -> str | None:
    if not value:
        return None
    if hasattr(value, "strftime"):
        return value.strftime("%Y-%m-%d %H:%M:%S")
    return str(value)
