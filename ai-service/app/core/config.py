"""环境变量配置，统一从 ai-service/.env 读取。"""

from functools import lru_cache
from urllib.parse import urlparse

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
    cors_origins: str = (
        "http://localhost:5173,http://127.0.0.1:5173,"
        "http://localhost:5174,http://127.0.0.1:5174,http://localhost:8080"
    )

    llm_base_url: str = ""
    llm_api_key: str = ""
    llm_model: str = ""
    llm_temperature: float = 0.2
    llm_max_tokens: int = 1200

    embedding_base_url: str = ""
    embedding_api_key: str = ""
    embedding_model: str = "bge-m3"
    embedding_dim: int = 1024
    embedding_batch_size: int = 16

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

    chat_rate_limit_per_minute: int = 20
    retrieval_top_k: int = 20
    rerank_top_k: int = 5
    retrieval_min_score: float = 0.35
    rrf_k: int = 60
    kb_chunk_size: int = 500
    kb_chunk_overlap: int = 80
    kb_product_doc_title: str = "商品库"
    kb_max_file_size: int = 20 * 1024 * 1024

    @property
    def cors_origin_list(self) -> list[str]:
        """把逗号分隔的跨域来源转换为列表。"""
        return [origin.strip() for origin in self.cors_origins.split(",") if origin.strip()]

    @property
    def rerank_endpoint(self) -> str:
        """Rerank 采用 DashScope 原生路径，兼容 OpenAI 兼容模式的 Base URL。"""
        base = (self.rerank_base_url or self.llm_base_url).rstrip("/")
        if not base:
            return ""
        if "/compatible-mode/" in base:
            host = base.split("/compatible-mode/")[0]
            return f"{host}/api/v1/services/rerank/text-rerank/text-rerank"
        if base.endswith("/rerank"):
            return base
        return f"{base}/rerank"

    @property
    def db_config(self) -> dict[str, object]:
        """把 AI_DB_DSN 解析为 PyMySQL 连接参数。"""
        parsed = urlparse(self.ai_db_dsn)
        return {
            "host": parsed.hostname or "127.0.0.1",
            "port": parsed.port or 3306,
            "user": parsed.username or "root",
            "password": parsed.password or "",
            "database": (parsed.path or "/smartquote").lstrip("/"),
            "charset": "utf8mb4",
        }


@lru_cache
def get_settings() -> Settings:
    """进程内单例配置，避免重复读取 .env。"""
    return Settings()
