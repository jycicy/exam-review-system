from __future__ import annotations

import json
import re
from typing import Any

from app.schemas import NO_EVIDENCE_TEXT

_FENCE = re.compile(r"```(?:json)?\s*(.*?)```", re.DOTALL | re.IGNORECASE)


def extract_json_object(text: str) -> dict[str, Any]:
    raw = text.strip()
    match = _FENCE.search(raw)
    if match:
        raw = match.group(1).strip()
    start = raw.find("{")
    end = raw.rfind("}")
    if start < 0 or end <= start:
        raise ValueError("模型没有返回 JSON 对象")
    data = json.loads(raw[start : end + 1])
    if not isinstance(data, dict):
        raise ValueError("模型 JSON 不是对象")
    return data


def enforce_answer_evidence(payload: dict[str, Any]) -> dict[str, Any]:
    """没有可见原文依据时，答案必须为空。依据必须是 visibleText 的子串。"""
    visible = str(payload.get("visibleText") or "")
    answer = payload.get("answer")
    evidence = payload.get("answerEvidence")
    stripped = False
    if answer is None or str(answer).strip() == "":
        payload["answer"] = None
        payload["answerEvidence"] = None if not evidence else str(evidence)
        if payload["answerEvidence"] == "":
            payload["answerEvidence"] = None
        payload["answerStripped"] = False
        return payload
    evidence_text = "" if evidence is None else str(evidence)
    if not evidence_text or evidence_text not in visible:
        payload["answer"] = None
        payload["answerEvidence"] = None
        stripped = True
    else:
        payload["answer"] = str(answer).strip()
        payload["answerEvidence"] = evidence_text
    payload["answerStripped"] = stripped
    return payload


def bind_citations(model_ids: list[str], allowed: dict[str, dict[str, Any]]) -> list[dict[str, Any]]:
    seen: set[str] = set()
    bound: list[dict[str, Any]] = []
    for item in model_ids:
        key = str(item)
        if key in seen or key not in allowed:
            continue
        seen.add(key)
        bound.append(allowed[key])
    return bound


def guard_model_explanation(
    content: str, model_ids: list[str], allowed: dict[str, dict[str, Any]]
) -> tuple[str, list[dict[str, Any]], str]:
    """引用必须来自本次检索。没有有效引用时丢弃模型正文。"""
    bound = bind_citations(model_ids, allowed)
    if not bound:
        return NO_EVIDENCE_TEXT, [], "no_evidence"
    footer = "\n\n标准答案以你已确认的记录为准，这段讲解不能改写标准答案。"
    return content.strip() + footer, bound, "real"
