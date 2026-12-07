"""评测执行脚本：跑全量评测集并打印报告。"""

from __future__ import annotations

import asyncio
import json
import logging

from app.core.config import get_settings
from app.services.eval_service import eval_service


async def main() -> None:
    logging.basicConfig(level=get_settings().log_level)
    result = await eval_service.run(None)
    print(json.dumps(result["report"], ensure_ascii=False, indent=2))


if __name__ == "__main__":
    asyncio.run(main())
