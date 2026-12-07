"""智能选型对话、会话管理与反馈路由。"""

from __future__ import annotations

import asyncio

from fastapi import APIRouter, Depends, Request
from fastapi.responses import StreamingResponse

from app.core.errors import ok
from app.core.rate_limit import check_chat_rate
from app.core.security import UserContext, require_permission, require_write_permission
from app.schemas.chat import AiChatRequest, FeedbackRequest
from app.services.chat_service import chat_service

router = APIRouter(tags=["chat"])


@router.post("/chat")
async def chat(
    payload: AiChatRequest,
    request: Request,
    user: UserContext = Depends(require_permission("ai:chat")),
) -> StreamingResponse:
    """SSE 流式对话，事件见 schema.md 6.7。"""
    check_chat_rate(request)
    await asyncio.to_thread(chat_service.ensure_conversation, payload.conversation_id, user)
    return StreamingResponse(
        chat_service.stream(payload, user),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "Connection": "keep-alive",
            "X-Accel-Buffering": "no",
        },
    )


@router.get("/conversations")
async def list_conversations(
    page: int = 1,
    size: int = 10,
    user: UserContext = Depends(require_permission("ai:conversation")),
) -> dict:
    """当前用户的历史会话。"""
    page = max(page, 1)
    size = min(max(size, 1), 50)
    return ok(await asyncio.to_thread(chat_service.list_conversations, user, page, size))


@router.get("/conversations/{conversation_id}")
async def conversation_detail(
    conversation_id: int,
    user: UserContext = Depends(require_permission("ai:conversation")),
) -> dict:
    """会话详情，含证据与方案。"""
    return ok(await asyncio.to_thread(chat_service.get_detail, conversation_id, user))


@router.post("/messages/{message_id}/feedback")
async def feedback(
    message_id: int,
    payload: FeedbackRequest,
    user: UserContext = Depends(require_write_permission("ai:chat")),
) -> dict:
    """点赞或点踩，点踩进入 bad case。"""
    await asyncio.to_thread(
        chat_service.submit_feedback, message_id, payload.feedback, payload.reason, user
    )
    return ok(None)
