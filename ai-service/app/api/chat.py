"""智能选型对话路由，编排在 T53 实现。"""

from fastapi import APIRouter
from fastapi.responses import JSONResponse

from app.api.deps import not_implemented
from app.schemas.chat import AiChatRequest

router = APIRouter(tags=["chat"])


@router.post("/chat")
async def chat(payload: AiChatRequest) -> JSONResponse:
    """SSE 对话接口占位，契约见 schema.md 9.8。"""
    return not_implemented("AI 对话将在 T53 实现")
