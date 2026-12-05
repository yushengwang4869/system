"""知识库路由，入库与检索在 T51-T52 实现。"""

from fastapi import APIRouter
from fastapi.responses import JSONResponse

from app.api.deps import not_implemented

router = APIRouter(prefix="/kb", tags=["kb"])


@router.get("/docs")
async def list_docs(
    status: str | None = None,
    page: int = 1,
    size: int = 10,
) -> JSONResponse:
    """知识库文档列表占位。"""
    return not_implemented("知识库文档列表将在 T51 实现")


@router.post("/rebuild")
async def rebuild() -> JSONResponse:
    """知识库重建占位。"""
    return not_implemented("知识库重建将在 T51 实现")
