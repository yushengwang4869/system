"""上传文档解析：PDF / Word / Markdown / TXT。"""

from __future__ import annotations

import io
import logging
from pathlib import PurePath

from app.core.errors import ApiException

logger = logging.getLogger(__name__)

SUPPORTED_SUFFIXES = {".pdf", ".docx", ".doc", ".md", ".markdown", ".txt"}


def extract_text(filename: str, data: bytes) -> str:
    """按扩展名抽取纯文本，失败统一转为业务异常。"""
    suffix = PurePath(filename or "").suffix.lower()
    if suffix not in SUPPORTED_SUFFIXES:
        raise ApiException(415, 41501, "仅支持 PDF / Word / Markdown / TXT")
    try:
        if suffix == ".pdf":
            return _extract_pdf(data)
        if suffix in {".docx", ".doc"}:
            return _extract_word(data)
        return _extract_plain(data)
    except ApiException:
        raise
    except Exception as exc:  # noqa: BLE001 - 第三方解析库异常需转业务提示
        logger.warning("文档解析失败 file=%s error=%s", filename, exc)
        raise ApiException(400, 40001, "文档解析失败，请检查文件是否损坏") from exc


def _extract_pdf(data: bytes) -> str:
    from pypdf import PdfReader

    reader = PdfReader(io.BytesIO(data))
    pages = [page.extract_text() or "" for page in reader.pages]
    return "\n".join(pages).strip()


def _extract_word(data: bytes) -> str:
    from docx import Document

    document = Document(io.BytesIO(data))
    blocks = [paragraph.text for paragraph in document.paragraphs]
    for table in document.tables:
        for row in table.rows:
            blocks.append(" ".join(cell.text for cell in row.cells))
    return "\n".join(block for block in blocks if block).strip()


def _extract_plain(data: bytes) -> str:
    for encoding in ("utf-8", "gb18030"):
        try:
            return data.decode(encoding).strip()
        except UnicodeDecodeError:
            continue
    raise ApiException(400, 40001, "文本编码无法识别，请使用 UTF-8")
