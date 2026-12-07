"""FastAPI 应用入口。"""

import logging

from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from app.api import chat, eval, kb
from app.core.config import get_settings
from app.core.errors import ApiException, fail
from app.core.logging import setup_logging

settings = get_settings()
setup_logging(settings.log_level)

logger = logging.getLogger(__name__)

app = FastAPI(title=settings.app_name, version=settings.app_version)

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origin_list,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(chat.router, prefix="/ai-api/v1")
app.include_router(kb.router, prefix="/ai-api/v1")
app.include_router(eval.router, prefix="/ai-api/v1")


@app.get("/health")
async def health() -> dict[str, str]:
    """健康检查，供后端与部署探针使用。"""
    return {
        "status": "UP",
        "service": settings.app_name,
        "version": settings.app_version,
    }


@app.exception_handler(ApiException)
async def handle_api_exception(request: Request, exc: ApiException) -> JSONResponse:
    """业务异常统一转换为 Result 结构。"""
    return JSONResponse(status_code=exc.status_code, content=fail(exc.code, exc.message))


@app.exception_handler(Exception)
async def handle_unexpected_exception(request: Request, exc: Exception) -> JSONResponse:
    """统一异常响应，避免向前端暴露堆栈。"""
    logger.exception("未处理异常, path=%s", request.url.path)
    return JSONResponse(status_code=500, content=fail(50001, "AI 服务异常"))
