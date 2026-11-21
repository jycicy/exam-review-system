from __future__ import annotations

import hmac
from typing import Any

from fastapi import Depends, FastAPI, Header, HTTPException

from app.guard import guard_model_explanation
from app.providers import UpstreamError, demo_parse, explain_with_model, parse_with_model
from app.rag import RagIndex
from app.schemas import (
    DEMO_EXPLAIN_PREFIX,
    DEMO_PARSE_DISCLAIMER,
    EXTRACTIVE_PREFIX,
    NO_EVIDENCE_TEXT,
    UNCONFIGURED_PARSE,
    DeleteRequest,
    ExplainRequest,
    ExplainResponse,
    IndexRequest,
    IndexResponse,
    ParseRequest,
    ParseResponse,
    SimilarRequest,
    SimilarResponse,
)
from app.settings import Settings, load_settings

app = FastAPI(title="exam-review-ai", version="1.0.0")
SETTINGS = load_settings()
try:
    INDEX = RagIndex(SETTINGS)
except RuntimeError:
    INDEX = None


def require_token(x_internal_token: str = Header(default="")) -> None:
    expected = SETTINGS.internal_token
    if not expected or not hmac.compare_digest(x_internal_token.encode(), expected.encode()):
        raise HTTPException(status_code=401, detail="内部令牌无效")


def rag() -> RagIndex:
    if INDEX is None:
        raise HTTPException(status_code=503, detail="嵌入模型未能加载，未改用演示向量")
    return INDEX


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "up"}


@app.get("/internal/status")
def status(_: None = Depends(require_token)) -> dict[str, Any]:
    if INDEX is None:
        return {
            "llmMode": SETTINGS.llm_mode(),
            "llmModel": "",
            "embeddingMode": "unavailable",
            "embeddingSemantic": False,
            "embeddingError": "嵌入模型未能加载",
            "message": "嵌入模型未能加载，未改用演示向量。",
        }
    return INDEX.status()


@app.post("/internal/parse", response_model=ParseResponse)
def parse_image(body: ParseRequest, _: None = Depends(require_token)) -> ParseResponse:
    mode = SETTINGS.llm_mode()
    if mode == "unconfigured":
        raise HTTPException(status_code=503, detail={"code": "AI_NOT_CONFIGURED", "message": UNCONFIGURED_PARSE})
    if mode == "misconfigured":
        raise HTTPException(status_code=503, detail={"code": "AI_MISCONFIGURED", "message": "真实模型配置不完整"})
    if mode == "demo":
        data = demo_parse()
        return ParseResponse(mode="demo", provider="demo", disclaimer=DEMO_PARSE_DISCLAIMER, **data)
    try:
        payload = parse_with_model(SETTINGS, body.imageBase64, body.mime, body.sceneCode)
    except UpstreamError as exc:
        raise HTTPException(status_code=502, detail={"code": "UPSTREAM_ERROR", "message": str(exc)}) from exc
    except ValueError as exc:
        raise HTTPException(status_code=502, detail={"code": "BAD_MODEL_OUTPUT", "message": str(exc)}) from exc
    options = payload.get("options") or []
    return ParseResponse(
        mode="real",
        provider="openai-compatible",
        questionType=payload.get("questionType"),
        stem=payload.get("stem"),
        options=options,
        answer=payload.get("answer"),
        answerEvidence=payload.get("answerEvidence"),
        visibleText=payload.get("visibleText"),
        disclaimer="解析结果尚未确认。没有原文依据的答案已被清空。",
        knowledgeHints=list(payload.get("knowledgeHints") or []),
        answerStripped=bool(payload.get("answerStripped")),
    )


def _extractive(prefix: str, body: ExplainRequest, hits: list[dict[str, Any]]) -> str:
    lines = [prefix]
    if body.standardAnswer:
        lines.append(f"你已确认的标准答案：{body.standardAnswer}。讲解不会改写它。")
    else:
        lines.append("本题还没有确认标准答案，这里不会猜测。")
    for index, hit in enumerate(hits, start=1):
        lines.append(f"[{index}] {hit['quote']}")
    return "\n".join(lines)


@app.post("/internal/explain", response_model=ExplainResponse)
def explain(body: ExplainRequest, _: None = Depends(require_token), index: RagIndex = Depends(rag)) -> ExplainResponse:
    mode = SETTINGS.llm_mode()
    if mode == "misconfigured":
        raise HTTPException(status_code=503, detail={"code": "AI_MISCONFIGURED", "message": "真实模型配置不完整"})
    query = " ".join([body.stem, body.userNote, *body.knowledgePoints])
    retrieval_mode, hits = index.retrieve(body.sceneId, query)
    if not hits:
        return ExplainResponse(
            mode="no_evidence",
            provider="none",
            retrievalMode=retrieval_mode,
            content=NO_EVIDENCE_TEXT,
            citations=[],
        )
    if mode == "real":
        allowed = {hit["chromaId"]: hit for hit in hits}
        try:
            raw = explain_with_model(
                SETTINGS,
                body.stem,
                [item.model_dump() for item in body.options],
                body.standardAnswer,
                hits,
            )
        except UpstreamError as exc:
            raise HTTPException(status_code=502, detail={"code": "UPSTREAM_ERROR", "message": str(exc)}) from exc
        except ValueError as exc:
            raise HTTPException(status_code=502, detail={"code": "BAD_MODEL_OUTPUT", "message": str(exc)}) from exc
        content, citations, out_mode = guard_model_explanation(
            str(raw.get("content") or ""),
            list(raw.get("citationChunkIds") or []),
            allowed,
        )
        return ExplainResponse(
            mode=out_mode,
            provider="openai-compatible",
            retrievalMode=retrieval_mode,
            content=content,
            citations=citations,
        )
    prefix = DEMO_EXPLAIN_PREFIX if mode == "demo" else EXTRACTIVE_PREFIX
    return ExplainResponse(
        mode="demo" if mode == "demo" else "extractive",
        provider="demo" if mode == "demo" else "none",
        retrievalMode=retrieval_mode,
        content=_extractive(prefix, body, hits),
        citations=hits,
    )


@app.post("/internal/index", response_model=IndexResponse)
def index_document(body: IndexRequest, _: None = Depends(require_token), index: RagIndex = Depends(rag)) -> IndexResponse:
    if not body.text.strip():
        raise HTTPException(status_code=400, detail="文档没有正文")
    try:
        chunks = index.index_text(body.documentId, body.sceneId, body.title, body.text)
    except UpstreamError as exc:
        raise HTTPException(status_code=503, detail={"code": "EMBEDDING_UNAVAILABLE", "message": str(exc)}) from exc
    return IndexResponse(embeddingMode=index.provider, semantic=index.semantic, chunks=chunks)


@app.post("/internal/delete-index")
def delete_index(body: DeleteRequest, _: None = Depends(require_token), index: RagIndex = Depends(rag)) -> dict[str, bool]:
    index.delete_document(body.documentId, body.chromaIds)
    return {"deleted": True}


@app.post("/internal/similar", response_model=SimilarResponse)
def similar(body: SimilarRequest, _: None = Depends(require_token), index: RagIndex = Depends(rag)) -> SimilarResponse:
    try:
        retrieval, items = index.rank_candidates(
            body.stem,
            body.knowledgePoints,
            [item.model_dump() for item in body.candidates],
        )
    except UpstreamError as exc:
        raise HTTPException(status_code=502, detail={"code": "UPSTREAM_ERROR", "message": str(exc)}) from exc
    mode = "demo" if index.provider == "demo" else ("semantic" if retrieval == "semantic" else "lexical")
    return SimilarResponse(mode=mode, retrievalMode=retrieval, items=items)
