"""repository 包：对外保持 ai_repository 兼容入口。"""

from app.repository.permission_repository import load_role_permissions

__all__ = ["load_role_permissions"]
