package com.examreview.ai;

import java.util.List;

public final class AiModels {
    private AiModels() {}

    public record Option(String key, String text) {}

    public record ParseRequest(long taskId, String imageBase64, String mime, String sceneCode) {}

    public record ParseResult(
            String mode,
            String provider,
            String questionType,
            String stem,
            List<Option> options,
            String answer,
            String answerEvidence,
            String visibleText,
            String disclaimer,
            List<String> knowledgeHints,
            boolean answerStripped
    ) {}

    public record Citation(String chromaId, long documentId, int chunkIndex, String quote, double score) {}

    public record ExplainRequest(
            long questionId,
            long sceneId,
            String stem,
            List<Option> options,
            String standardAnswer,
            List<String> knowledgePoints,
            String userNote
    ) {}

    public record ExplainResult(String mode, String provider, String retrievalMode, String content, List<Citation> citations) {}

    public record Chunk(String chromaId, int chunkIndex, String content, int tokenCount) {}

    public record IndexRequest(long documentId, long sceneId, String title, String text) {}

    public record IndexResult(String embeddingMode, boolean semantic, List<Chunk> chunks) {}

    public record DeleteRequest(long documentId, List<String> chromaIds) {}

    public record Candidate(String source, long id, String stem, List<String> knowledgePoints) {}

    public record SimilarRequest(long sceneId, String stem, List<String> knowledgePoints, List<Candidate> candidates) {}

    public record SimilarItem(String source, long id, double score, String reason) {}

    public record SimilarResult(String mode, String retrievalMode, List<SimilarItem> items) {}

    public record Status(
            String llmMode,
            String llmModel,
            String embeddingMode,
            boolean embeddingSemantic,
            String embeddingError,
            String message
    ) {
        public static Status offline() {
            return new Status("unknown", "", "unknown", false, "智能服务未启动", "智能服务未启动。手工录入和复习仍可使用，不会显示为识别成功。");
        }
    }
}
