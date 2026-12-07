"""AI 对话编排、SSE 事件与持久化。"""

from __future__ import annotations

import asyncio
import json
import logging
from collections.abc import AsyncIterator
from typing import Any

from app.clients.base import AiClientError, AiTimeoutError
from app.core.errors import ApiException
from app.core.security import UserContext
from app.graph.builder import get_graph
from app.repository import conversation_repository
from app.schemas.chat import AiChatRequest

logger = logging.getLogger(__name__)

HEARTBEAT_SECONDS = 15
OVERALL_TIMEOUT_SECONDS = 60


class ChatService:
    """把 LangGraph 执行结果转换为 SSE 事件。"""

    def ensure_conversation(self, conversation_id: int | None, user: UserContext) -> None:
        """对话开始前校验归属，避免跨用户读取。"""
        if not conversation_id:
            return
        conversation = conversation_repository.get_conversation(conversation_id)
        if not conversation:
            raise ApiException(404, 40401, "会话不存在")
        if int(conversation["user_id"]) != user.user_id and user.role != "ADMIN":
            raise ApiException(403, 40301, "无权访问该会话")

    async def stream(self, payload: AiChatRequest, user: UserContext) -> AsyncIterator[str]:
        """启动生产任务并从队列读取事件，期间发送心跳。"""
        queue: asyncio.Queue = asyncio.Queue()

        async def emit(event: str, data: dict[str, Any]) -> None:
            await queue.put((event, data))

        async def finish() -> None:
            await queue.put(None)

        producer = asyncio.create_task(self._produce(payload, user, emit, finish))
        try:
            while True:
                try:
                    item = await asyncio.wait_for(queue.get(), timeout=HEARTBEAT_SECONDS)
                except TimeoutError:
                    yield _sse("heartbeat", {})
                    continue
                if item is None:
                    break
                event, data = item
                yield _sse(event, data)
        finally:
            if not producer.done():
                producer.cancel()

    async def _produce(
        self,
        payload: AiChatRequest,
        user: UserContext,
        emit,
        finish,
    ) -> None:
        try:
            conversation_id, history = await asyncio.to_thread(
                self._prepare_conversation, payload, user
            )
            state = {
                "conversation_id": conversation_id,
                "customer_id": payload.customer_id,
                "user_id": user.user_id,
                "message": payload.message,
                "history": history,
                "emit": emit,
            }
            result = await asyncio.wait_for(
                get_graph().ainvoke(state), timeout=OVERALL_TIMEOUT_SECONDS
            )
            await self._persist_and_notify(payload, conversation_id, result, emit)
        except TimeoutError:
            await emit("error", {"code": 50401, "msg": "AI 响应超时", "retryable": True})
        except AiTimeoutError:
            await emit("error", {"code": 50401, "msg": "AI 响应超时", "retryable": True})
        except AiClientError as exc:
            await emit("error", {"code": exc.code, "msg": exc.message, "retryable": True})
        except ApiException as exc:
            await emit("error", {"code": exc.code, "msg": exc.message, "retryable": False})
        except Exception:  # noqa: BLE001 - 生产任务不能把异常抛给 SSE 连接
            logger.exception("AI 对话处理失败")
            await emit("error", {"code": 50001, "msg": "AI 服务异常", "retryable": True})
        finally:
            await finish()

    def _prepare_conversation(
        self, payload: AiChatRequest, user: UserContext
    ) -> tuple[int, list[dict[str, str]]]:
        conversation_id = payload.conversation_id
        if not conversation_id:
            conversation_id = conversation_repository.create_conversation(
                user.user_id, payload.customer_id, payload.message[:30]
            )
        history = conversation_repository.list_recent_messages(conversation_id, 6)
        conversation_repository.add_message(conversation_id, "user", payload.message)
        return conversation_id, history

    async def _persist_and_notify(
        self,
        payload: AiChatRequest,
        conversation_id: int,
        result: dict[str, Any],
        emit,
    ) -> None:
        reply = str(result.get("reply") or "抱歉，暂时无法生成方案，请稍后重试。")
        plan = result.get("plan") or {
            "items": [],
            "totalAmount": 0,
            "suggestions": [],
            "ruleBased": False,
        }
        evidence = {
            "intent": result.get("intent") or {},
            "evidence": result.get("candidates") or [],
            "plan": plan,
        }
        message_id = await asyncio.to_thread(
            conversation_repository.add_message,
            conversation_id,
            "assistant",
            reply,
            "done",
            evidence,
        )
        plan_payload = {
            **plan,
            "conversationId": conversation_id,
            "messageId": message_id,
        }
        await emit("plan", plan_payload)
        await emit("done", {"conversationId": conversation_id, "messageId": message_id})

    def list_conversations(self, user: UserContext, page: int, size: int) -> dict[str, Any]:
        """当前用户的会话列表。"""
        rows, total = conversation_repository.list_conversations(user.user_id, page, size)
        return {
            "records": [_conversation_vo(row) for row in rows],
            "total": total,
            "page": page,
            "size": size,
            "pages": (total + size - 1) // size if size > 0 else 0,
        }

    def get_detail(self, conversation_id: int, user: UserContext) -> dict[str, Any]:
        """会话详情与全部消息。"""
        conversation = conversation_repository.get_conversation(conversation_id)
        if not conversation:
            raise ApiException(404, 40401, "会话不存在")
        if int(conversation["user_id"]) != user.user_id and user.role != "ADMIN":
            raise ApiException(403, 40301, "无权访问该会话")
        messages = conversation_repository.list_messages(conversation_id)
        detail = _conversation_vo(conversation)
        detail["messages"] = [_message_vo(message) for message in messages]
        return detail

    def submit_feedback(
        self, message_id: int, feedback: int, reason: str | None, user: UserContext
    ) -> None:
        """点赞/点踩；点踩写入 bad case。"""
        if feedback not in (-1, 1):
            raise ApiException(400, 40001, "反馈值只能是 1 或 -1")
        message = conversation_repository.get_message_with_owner(message_id)
        if not message:
            raise ApiException(404, 40401, "消息不存在")
        if int(message["owner_id"]) != user.user_id and user.role != "ADMIN":
            raise ApiException(403, 40301, "无权操作该消息")
        text = (reason or "").strip() or ("用户点踩未填写原因" if feedback == -1 else None)
        conversation_repository.update_feedback(message_id, feedback, text)
        if feedback == -1:
            conversation_repository.create_bad_case(
                message_id, int(message["conversation_id"]), text or "用户点踩"
            )


def _conversation_vo(row: dict[str, Any]) -> dict[str, Any]:
    return {
        "id": int(row["id"]),
        "title": row.get("title", ""),
        "customerId": row.get("customer_id"),
        "status": row.get("status", "ACTIVE"),
        "lastMessage": row.get("last_message") or "",
        "createdAt": _format_time(row.get("created_at")),
        "updatedAt": _format_time(row.get("updated_at")),
    }


def _message_vo(row: dict[str, Any]) -> dict[str, Any]:
    return {
        "id": int(row["id"]),
        "conversationId": int(row["conversation_id"]),
        "role": row.get("role", ""),
        "content": row.get("content", ""),
        "stage": row.get("stage"),
        "evidence": row.get("evidence"),
        "feedback": row.get("feedback"),
        "feedbackReason": row.get("feedback_reason"),
        "createdAt": _format_time(row.get("created_at")),
    }


def _format_time(value: Any) -> str | None:
    if not value:
        return None
    if hasattr(value, "strftime"):
        return value.strftime("%Y-%m-%d %H:%M:%S")
    return str(value)


def _sse(event: str, data: dict[str, Any]) -> str:
    return f"event: {event}\ndata: {json.dumps(data, ensure_ascii=False)}\n\n"


chat_service = ChatService()
