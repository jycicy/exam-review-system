from __future__ import annotations

from typing import Any

import chromadb
from chromadb.api.types import Documents, Embeddings, EmbeddingFunction
from chromadb.utils.embedding_functions import register_embedding_function
from langchain_core.documents import Document
from langchain_text_splitters import RecursiveCharacterTextSplitter

from app.providers import UpstreamError, demo_hash_vectors, embed_openai, lexical_score
from app.settings import Settings

DISTANCE_MAX = 0.75
LEXICAL_MIN = 0.02


@register_embedding_function
class OpenAiCompatibleEmbedding(EmbeddingFunction[Documents]):
    def __init__(self, settings: Settings) -> None:
        self._settings = settings

    def __call__(self, input: Documents) -> Embeddings:
        return embed_openai(self._settings, list(input))

    @staticmethod
    def name() -> str:
        return "openai_compatible"

    @staticmethod
    def build_from_config(config: dict[str, Any]) -> "OpenAiCompatibleEmbedding":
        raise RuntimeError("openai embedding is constructed from environment, not from chroma config")

    def get_config(self) -> dict[str, Any]:
        return {"model": self._settings.embedding_model}

    def default_space(self) -> str:
        return "cosine"


@register_embedding_function
class DemoTokenHashEmbedding(EmbeddingFunction[Documents]):
    def __init__(self) -> None:
        self._semantic = False

    def __call__(self, input: Documents) -> Embeddings:
        return demo_hash_vectors(list(input))

    @staticmethod
    def name() -> str:
        return "demo_token_hash"

    @staticmethod
    def build_from_config(config: dict[str, Any]) -> "DemoTokenHashEmbedding":
        return DemoTokenHashEmbedding()

    def get_config(self) -> dict[str, Any]:
        return {"semantic": False}

    def default_space(self) -> str:
        return "cosine"


class RagIndex:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self.provider = settings.resolved_embedding_provider()
        self.semantic = False
        self.load_error = ""
        self.client = chromadb.PersistentClient(path=settings.chroma_dir)
        self.ef: Any = None
        self.collection = None
        self._load()

    def _load(self) -> None:
        try:
            if self.provider == "off":
                self.load_error = "嵌入已关闭"
                return
            if self.provider == "demo":
                self.ef = DemoTokenHashEmbedding()
                self.semantic = False
            elif self.provider == "openai":
                if not self.settings.embedding_ready_openai:
                    self.provider = "misconfigured"
                    self.load_error = "嵌入密钥或模型名为空"
                    return
                self.ef = OpenAiCompatibleEmbedding(self.settings)
                self.semantic = True
            elif self.provider == "local":
                if self.settings.local_embedding_model not in {"", "all-MiniLM-L6-v2"}:
                    self.provider = "misconfigured"
                    self.load_error = "当前只内置 all-MiniLM-L6-v2，其他本地模型名需要另行接入"
                    return
                from chromadb.utils.embedding_functions import ONNXMiniLM_L6_V2

                self.ef = ONNXMiniLM_L6_V2()
                self.semantic = True
                self.provider = "local-minilm"
            else:
                self.provider = "misconfigured"
                self.load_error = "未知嵌入提供方"
                return
            self.collection = self.client.get_or_create_collection(
                name=self.collection_name,
                embedding_function=self.ef,
                metadata={"hnsw:space": "cosine"},
            )
        except Exception as exc:  # noqa: BLE001 - 启动失败要变成明确状态，而不是伪装可用
            self.collection = None
            self.semantic = False
            self.load_error = "嵌入模型未能加载"
            self.provider = "unavailable"
            raise RuntimeError(self.load_error) from exc

    @property
    def collection_name(self) -> str:
        return {
            "demo": "kb_demo",
            "openai": "kb_openai",
            "local": "kb_local_minilm",
            "local-minilm": "kb_local_minilm",
        }.get(self.provider, "kb_other")

    def status(self) -> dict[str, Any]:
        llm = self.settings.llm_mode()
        return {
            "llmMode": llm,
            "llmModel": self.settings.llm_model if llm == "real" else "",
            "embeddingMode": self.provider,
            "embeddingSemantic": self.semantic,
            "embeddingError": self.load_error,
            "message": self.public_message(),
        }

    def public_message(self) -> str:
        llm = self.settings.llm_mode()
        if llm == "demo":
            return "演示模式：解析不读取图片，讲解只摘录切片，嵌入不是语义向量。"
        if llm == "misconfigured":
            return "已要求真实模型，但密钥不完整。系统不会改用演示结果。"
        parts = []
        if llm == "unconfigured":
            parts.append("生成模型未配置。截图解析不可用；检索命中时只摘录原文，不编造讲解。")
        else:
            parts.append("生成模型已配置，讲解会受引用约束。")
        if self.provider == "local-minilm":
            parts.append("嵌入使用本地真实模型 all-MiniLM-L6-v2，英文短文本更合适。")
        elif self.provider == "openai":
            parts.append("嵌入使用已配置的兼容接口。")
        elif self.provider == "demo":
            parts.append("当前是演示词元哈希，不是语义嵌入。")
        elif self.load_error:
            parts.append(self.load_error)
        return "".join(parts)

    def index_text(self, document_id: int, scene_id: int, title: str, text: str) -> list[dict[str, Any]]:
        if self.collection is None:
            raise UpstreamError(self.load_error or "嵌入不可用")
        splitter = RecursiveCharacterTextSplitter(
            chunk_size=500,
            chunk_overlap=80,
            separators=["\n\n", "\n", "。", "；", ". ", " ", ""],
        )
        pieces = splitter.split_documents(
            [Document(page_content=text, metadata={"title": title, "document_id": document_id, "scene_id": scene_id})]
        )
        self.delete_document(document_id, [])
        ids: list[str] = []
        documents: list[str] = []
        metadatas: list[dict[str, Any]] = []
        chunks: list[dict[str, Any]] = []
        for index, piece in enumerate(pieces):
            content = piece.page_content.strip()
            if not content:
                continue
            chroma_id = f"doc{document_id}_c{index}"
            ids.append(chroma_id)
            documents.append(content)
            metadatas.append(
                {
                    "document_id": int(document_id),
                    "scene_id": int(scene_id),
                    "chunk_index": index,
                    "title": title[:80],
                }
            )
            chunks.append(
                {
                    "chromaId": chroma_id,
                    "chunkIndex": index,
                    "content": content,
                    "tokenCount": max(1, len(content.split())),
                }
            )
        if ids:
            self.collection.add(ids=ids, documents=documents, metadatas=metadatas)
        return chunks

    def delete_document(self, document_id: int, chroma_ids: list[str]) -> None:
        names = []
        try:
            listed = self.client.list_collections()
            names = [item.name if hasattr(item, "name") else str(item) for item in listed]
        except Exception:
            names = []
        for name in names:
            try:
                collection = self.client.get_collection(name)
            except Exception:
                continue
            try:
                collection.delete(where={"document_id": int(document_id)})
            except Exception:
                if chroma_ids:
                    try:
                        collection.delete(ids=chroma_ids)
                    except Exception:
                        continue

    def retrieve(self, scene_id: int, query: str, limit: int = 4) -> tuple[str, list[dict[str, Any]]]:
        if self.collection is None:
            raise UpstreamError(self.load_error or "嵌入不可用")
        if not self.semantic:
            return "demo-lexical", self._lexical(scene_id, query, limit)
        try:
            result = self.collection.query(
                query_texts=[query],
                n_results=limit,
                where={"scene_id": int(scene_id)},
                include=["documents", "metadatas", "distances"],
            )
        except Exception:
            return "semantic", []
        ids = (result.get("ids") or [[]])[0]
        docs = (result.get("documents") or [[]])[0]
        metas = (result.get("metadatas") or [[]])[0]
        distances = (result.get("distances") or [[]])[0]
        hits: list[dict[str, Any]] = []
        for chroma_id, document, meta, distance in zip(ids, docs, metas, distances):
            if distance is None or float(distance) > DISTANCE_MAX:
                continue
            meta = meta or {}
            quote = (document or "")[:400]
            hits.append(
                {
                    "chromaId": chroma_id,
                    "documentId": int(meta.get("document_id")),
                    "chunkIndex": int(meta.get("chunk_index", 0)),
                    "quote": quote,
                    "score": round(max(0.0, 1.0 - float(distance)), 4),
                }
            )
        return "semantic", hits

    def _lexical(self, scene_id: int, query: str, limit: int) -> list[dict[str, Any]]:
        try:
            got = self.collection.get(where={"scene_id": int(scene_id)}, include=["documents", "metadatas"])
        except Exception:
            return []
        ids = got.get("ids") or []
        docs = got.get("documents") or []
        metas = got.get("metadatas") or []
        scored: list[dict[str, Any]] = []
        for chroma_id, document, meta in zip(ids, docs, metas):
            score = lexical_score(query, document or "")
            if score < LEXICAL_MIN:
                continue
            meta = meta or {}
            scored.append(
                {
                    "chromaId": chroma_id,
                    "documentId": int(meta.get("document_id")),
                    "chunkIndex": int(meta.get("chunk_index", 0)),
                    "quote": (document or "")[:400],
                    "score": round(score, 4),
                }
            )
        scored.sort(key=lambda item: item["score"], reverse=True)
        return scored[:limit]

    def rank_candidates(self, stem: str, knowledge: list[str], candidates: list[dict[str, Any]]) -> tuple[str, list[dict[str, Any]]]:
        allowed = {(item["source"], int(item["id"])) for item in candidates}
        query = stem + " " + " ".join(knowledge)
        ranked: list[dict[str, Any]] = []
        mode = "lexical"
        if self.semantic and self.collection is not None and candidates:
            try:
                texts = [query] + [item["stem"] + " " + " ".join(item.get("knowledgePoints") or []) for item in candidates]
                vectors = self.ef(texts)
                query_vector = vectors[0]
                mode = "semantic"
                for candidate, vector in zip(candidates, vectors[1:]):
                    score = _cosine(query_vector, vector)
                    if score <= 0:
                        continue
                    key = (candidate["source"], int(candidate["id"]))
                    if key not in allowed:
                        continue
                    ranked.append(
                        {
                            "source": candidate["source"],
                            "id": int(candidate["id"]),
                            "score": round(float(score), 4),
                            "reason": "按本地或已配置嵌入的余弦相似度排序，未生成新题。",
                        }
                    )
            except UpstreamError:
                raise
            except Exception:
                ranked = []
                mode = "lexical"
        if mode == "lexical":
            for candidate in candidates:
                text = candidate["stem"] + " " + " ".join(candidate.get("knowledgePoints") or [])
                score = lexical_score(query, text)
                shared = set(knowledge) & set(candidate.get("knowledgePoints") or [])
                if shared:
                    score += 0.15 * len(shared)
                if score <= 0:
                    continue
                ranked.append(
                    {
                        "source": candidate["source"],
                        "id": int(candidate["id"]),
                        "score": round(score, 4),
                        "reason": "按词面重合和知识点重合排序，不是语义向量。"
                        if not self.semantic
                        else "嵌入暂不可用，已改为词面重合。",
                    }
                )
        ranked.sort(key=lambda item: item["score"], reverse=True)
        unique: list[dict[str, Any]] = []
        seen: set[tuple[str, int]] = set()
        for item in ranked:
            key = (item["source"], item["id"])
            if key in seen or key not in allowed:
                continue
            seen.add(key)
            unique.append(item)
            if len(unique) == 5:
                break
        retrieval = "semantic" if mode == "semantic" else ("demo-lexical" if self.provider == "demo" else "lexical")
        return retrieval, unique


def _cosine(left: Sequence[float], right: Sequence[float]) -> float:
    if left is None or right is None or len(left) == 0 or len(left) != len(right):
        return 0.0
    dot = float(sum(float(a) * float(b) for a, b in zip(left, right)))
    na = float(sum(float(a) * float(a) for a in left)) ** 0.5
    nb = float(sum(float(b) * float(b) for b in right)) ** 0.5
    if na == 0 or nb == 0:
        return 0.0
    return dot / (na * nb)
