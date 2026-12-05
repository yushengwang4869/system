"""路由公共依赖与骨架辅助函数。"""

from fastapi.responses import JSONResponse


def not_implemented(message: str) -> JSONResponse:
    """骨架阶段统一返回 501，避免假装功能已可用。"""
    return JSONResponse(
        status_code=501,
        content={"code": 50001, "msg": message, "data": None, "traceId": ""},
    )
