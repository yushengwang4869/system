"""环境变量配置，统一从 ai-service/.env 读取。"""

from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """AI 服务配置，字段名自动映射为大写环境变量。"""

    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
        case_sensitive=False,
    )

    app_name: str = "smartquote-ai"
    app_version: str = "0.1.0"
    env: str = "dev"
    port: int = 8000
    log_level: str = "INFO"
    cors_origins: str = "http://localhost:5173,http://localhost:8080"

    llm_base_url: str = ""
    llm_api_key: str = ""
    llm_model: str = ""

    embedding_base_url: str = ""
    embedding_api_key: str = ""
    embedding_model: str = "bge-m3"

    rerank_base_url: str = ""
    rerank_api_key: str = ""
    rerank_model: str = "bge-reranker-v2-m3"

    qdrant_url: str = "http://127.0.0.1:6333"
    qdrant_collection: str = "smartquote_kb"

    ai_db_dsn: str = (
        "mysql+pymysql://smartquote:smartquote_dev@127.0.0.1:3306/smartquote?charset=utf8mb4"
    )

    jwt_secret: str = ""

    connect_timeout_seconds: float = 5.0
    request_timeout_seconds: float = 60.0

    @property
    def cors_origin_list(self) -> list[str]:
        """把逗号分隔的跨域来源转换为列表。"""
        return [origin.strip() for origin in self.cors_origins.split(",") if origin.strip()]


@lru_cache
def get_settings() -> Settings:
    """进程内单例配置，避免重复读取 .env。"""
    return Settings()
