"""评测路由，评测集与报告在 T55 实现。"""

from fastapi import APIRouter
from fastapi.responses import JSONResponse

from app.api.deps import not_implemented

router = APIRouter(prefix="/eval", tags=["eval"])


@router.get("/report")
async def report() -> JSONResponse:
    """评测报告占位。"""
    return not_implemented("评测报告将在 T55 实现")
