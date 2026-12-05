"""日志初始化。"""

import logging


def setup_logging(level: str = "INFO") -> None:
    """按统一格式初始化根日志，重复调用不会叠加 handler。"""
    root = logging.getLogger()
    if root.handlers:
        root.setLevel(level.upper())
        return
    logging.basicConfig(
        level=level.upper(),
        format="%(asctime)s %(levelname)s [%(name)s] %(message)s",
    )
