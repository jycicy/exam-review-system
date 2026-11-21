from __future__ import annotations

import os
from dataclasses import dataclass


def _env(name: str, default: str = "") -> str:
    return os.environ.get(name, default).strip()


@dataclass
class Settings:
    ai_mode: str
    llm_base_url: str
    llm_api_key: str
    llm_model: str
    llm_vision_model: str
    llm_json_mode: bool
    embedding_provider: str
    embedding_base_url: str
    embedding_api_key: str
    embedding_model: str
    local_embedding_model: str
    chroma_dir: str
    internal_token: str
    host: str
    port: int

    @property
    def llm_ready(self) -> bool:
        return bool(self.llm_base_url and self.llm_api_key and self.llm_model)

    @property
    def embedding_ready_openai(self) -> bool:
        return bool(self.embedding_base_url and self.embedding_api_key and self.embedding_model)

    def llm_mode(self) -> str:
        if self.ai_mode == "demo":
            return "demo"
        if self.ai_mode == "real":
            return "real" if self.llm_ready else "misconfigured"
        return "real" if self.llm_ready else "unconfigured"

    def resolved_embedding_provider(self) -> str:
        choice = self.embedding_provider
        if choice == "auto":
            if self.ai_mode == "demo":
                return "demo"
            if self.embedding_ready_openai:
                return "openai"
            return "local"
        return choice


def load_settings() -> Settings:
    mode = _env("AI_MODE", "auto").lower()
    if mode not in {"auto", "demo", "real"}:
        mode = "auto"
    provider = _env("EMBEDDING_PROVIDER", "auto").lower()
    if provider not in {"auto", "openai", "local", "demo", "off"}:
        provider = "auto"
    base = _env("LLM_BASE_URL").rstrip("/")
    embed_base = _env("EMBEDDING_BASE_URL").rstrip("/") or base
    embed_key = _env("EMBEDDING_API_KEY") or _env("LLM_API_KEY")
    return Settings(
        ai_mode=mode,
        llm_base_url=base,
        llm_api_key=_env("LLM_API_KEY"),
        llm_model=_env("LLM_MODEL"),
        llm_vision_model=_env("LLM_VISION_MODEL") or _env("LLM_MODEL"),
        llm_json_mode=_env("LLM_JSON_MODE", "false").lower() == "true",
        embedding_provider=provider,
        embedding_base_url=embed_base,
        embedding_api_key=embed_key,
        embedding_model=_env("EMBEDDING_MODEL"),
        local_embedding_model=_env("LOCAL_EMBEDDING_MODEL", "all-MiniLM-L6-v2"),
        chroma_dir=_env("CHROMA_DIR", "./data/chroma"),
        internal_token=_env("INTERNAL_AI_TOKEN"),
        host=_env("AI_HOST", "0.0.0.0"),
        port=int(_env("AI_PORT", "43122") or "43122"),
    )
