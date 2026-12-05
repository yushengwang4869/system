"""公共模型与命名转换。"""

from pydantic import BaseModel, ConfigDict


def to_camel(value: str) -> str:
    """把 snake_case 转为 camelCase，与接口契约保持一致。"""
    parts = value.split("_")
    return parts[0] + "".join(part.capitalize() for part in parts[1:])


class CamelModel(BaseModel):
    """对外 JSON 使用 camelCase，同时允许按字段名赋值。"""

    model_config = ConfigDict(
        alias_generator=to_camel,
        populate_by_name=True,
        extra="ignore",
    )


class HealthResponse(BaseModel):
    """健康检查响应。"""

    status: str
    service: str
    version: str
