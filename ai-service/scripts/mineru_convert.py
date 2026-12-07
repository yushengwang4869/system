"""文档转换脚本：把 PDF/Word/Markdown/TXT 转为可入库文本。"""

from __future__ import annotations

import argparse
from pathlib import Path

from app.rag.parser import extract_text


def main() -> None:
    parser = argparse.ArgumentParser(description="转换文档为纯文本")
    parser.add_argument("path", help="待转换文件路径")
    args = parser.parse_args()
    target = Path(args.path)
    print(extract_text(target.name, target.read_bytes()))


if __name__ == "__main__":
    main()
