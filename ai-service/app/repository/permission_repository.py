"""角色权限查询。"""

from __future__ import annotations

from app.repository.base import query_all


def load_role_permissions(role_code: str) -> set[str]:
    """查询角色拥有的权限码；角色为空或不存在返回空集合。"""
    if not role_code:
        return set()
    rows = query_all(
        """
        SELECT p.code
        FROM sys_permission p
        JOIN sys_role_permission rp ON rp.permission_id = p.id
        WHERE rp.role_code = %s
        """,
        (role_code,),
    )
    return {str(row["code"]) for row in rows}
