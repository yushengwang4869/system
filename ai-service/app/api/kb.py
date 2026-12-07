"""知识库路由：文档上传、列表、删除与重建索引。"""

from __future__ import annotations

import asyncio

from fastapi import APIRouter, BackgroundTasks, Body, Depends, File, Form, UploadFile

from app.core.errors import ApiException, ok
from app.core.security import UserContext, require_permission, require_write_permission
from app.schemas.kb import KbRebuildRequest
from app.services.kb_service import kb_service

router = APIRouter(prefix="/kb", tags=["kb"])

ALLOWED_SOURCE_TYPES = {"MANUAL", "FAQ", "QUOTE"}


@router.get("/docs")
async def list_docs(
    status: str | None = None,
    page: int = 1,
    size: int = 10,
    _: UserContext = Depends(require_permission("ai:kb")),
) -> dict:
    """分页查询文档与索引状态。"""
    page = max(page, 1)
    size = min(max(size, 1), 100)
    return ok(await asyncio.to_thread(kb_service.list_docs, status, page, size))


@router.post("/docs")
async def upload_doc(
    background: BackgroundTasks,
    file: UploadFile = File(...),
    title: str = Form(default=""),
    source_type: str = Form(default="MANUAL", alias="sourceType"),
    user: UserContext = Depends(require_write_permission("ai:kb")),
) -> dict:
    """上传文档并异步建立索引。"""
    if source_type not in ALLOWED_SOURCE_TYPES:
        raise ApiException(400, 40001, "来源类型不合法")
    data = await file.read()
    doc = await kb_service.create_upload(
        file.filename or "document", title, source_type, data, user.user_id
    )
    background.add_task(kb_service.process_doc, doc["id"])
    return ok(doc)


@router.delete("/docs/{doc_id}")
async def delete_doc(
    doc_id: int,
    _: UserContext = Depends(require_write_permission("ai:kb")),
) -> dict:
    """删除文档、分块与向量。"""
    try:
        await kb_service.delete_doc(doc_id)
    except LookupError as exc:
        raise ApiException(404, 40401, "文档不存在") from exc
    return ok(None)


@router.post("/rebuild")
async def rebuild(
    background: BackgroundTasks,
    payload: KbRebuildRequest | None = Body(default=None),
    user: UserContext = Depends(require_write_permission("ai:kb")),
) -> dict:
    """重建单个文档或全量知识库。"""
    doc_id = payload.doc_id if payload else None
    task = await kb_service.rebuild(doc_id, user.user_id)
    if doc_id:
        background.add_task(kb_service.process_doc, doc_id)
    else:
        background.add_task(kb_service.rebuild_all, user.user_id)
    return ok(task)
