"""文档解析与评测指标单测。"""

from __future__ import annotations

import io

import pytest

from app.core.errors import ApiException
from app.rag.parser import extract_text
from app.services.eval_service import _mrr, _recall


def test_extract_plain_text() -> None:
    assert extract_text("a.txt", "  你好世界  ".encode()) == "你好世界"


def test_extract_markdown_text() -> None:
    assert "标题" in extract_text("a.md", "# 标题\n正文".encode())


def test_extract_word_text() -> None:
    from docx import Document

    document = Document()
    document.add_paragraph("应急救援训练")
    buffer = io.BytesIO()
    document.save(buffer)
    assert "应急救援训练" in extract_text("a.docx", buffer.getvalue())


def test_extract_unsupported_type() -> None:
    with pytest.raises(ApiException) as error:
        extract_text("a.exe", b"x")
    assert error.value.code == 41501


def test_recall_and_mrr() -> None:
    assert _recall([1001, 1002], [1001, 1002]) == 1.0
    assert _recall([1001], [1001, 1002]) == 0.5
    assert _recall([], []) == 1.0
    assert _recall([1001], []) == 0.0
    assert _mrr([1002, 1001], [1001]) == 0.5
    assert _mrr([1002], [1001]) == 0.0
