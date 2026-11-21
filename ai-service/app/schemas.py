from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, Field


class OptionIn(BaseModel):
    key: str
    text: str


class ParseRequest(BaseModel):
    taskId: int
    imageBase64: str = ""
    mime: str = "image/png"
    sceneCode: str = ""


class ParseResponse(BaseModel):
    mode: str
    provider: str
    questionType: str | None = None
    stem: str | None = None
    options: list[OptionIn] = Field(default_factory=list)
    answer: str | None = None
    answerEvidence: str | None = None
    visibleText: str | None = None
    disclaimer: str
    knowledgeHints: list[str] = Field(default_factory=list)
    answerStripped: bool = False


class CitationOut(BaseModel):
    chromaId: str
    documentId: int
    chunkIndex: int
    quote: str
    score: float


class ExplainRequest(BaseModel):
    questionId: int
    sceneId: int
    stem: str
    options: list[OptionIn] = Field(default_factory=list)
    standardAnswer: str | None = None
    knowledgePoints: list[str] = Field(default_factory=list)
    userNote: str = ""


class ExplainResponse(BaseModel):
    mode: str
    provider: str
    retrievalMode: str
    content: str
    citations: list[CitationOut] = Field(default_factory=list)


class IndexRequest(BaseModel):
    documentId: int
    sceneId: int
    title: str
    text: str


class ChunkOut(BaseModel):
    chromaId: str
    chunkIndex: int
    content: str
    tokenCount: int


class IndexResponse(BaseModel):
    embeddingMode: str
    semantic: bool
    chunks: list[ChunkOut]


class DeleteRequest(BaseModel):
    documentId: int
    chromaIds: list[str] = Field(default_factory=list)


class CandidateIn(BaseModel):
    source: Literal["BANK", "USER"]
    id: int
    stem: str
    knowledgePoints: list[str] = Field(default_factory=list)


class SimilarRequest(BaseModel):
    sceneId: int
    stem: str
    knowledgePoints: list[str] = Field(default_factory=list)
    candidates: list[CandidateIn] = Field(default_factory=list)


class SimilarItem(BaseModel):
    source: str
    id: int
    score: float
    reason: str


class SimilarResponse(BaseModel):
    mode: str
    retrievalMode: str
    items: list[SimilarItem]


NO_EVIDENCE_TEXT = "知识库中没有达到阈值的依据，未生成讲解，也未猜测标准答案。"
UNCONFIGURED_PARSE = "未配置视觉模型，不能解析截图，也不会猜测题目或标准答案。"
DEMO_PARSE_DISCLAIMER = "演示模式：适配器不读取图片，不返回标准答案。请手工填写题目。"
EXTRACTIVE_PREFIX = "以下内容摘自已授权知识库切片，不是大模型生成。"
DEMO_EXPLAIN_PREFIX = "演示模式：以下为基于已索引切片的模板摘录，不是大模型生成，也不是语义检索。"
