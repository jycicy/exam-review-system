package com.examreview.api;

import com.examreview.reviewalg.OptionChecks;

import java.math.BigDecimal;
import java.util.List;

public final class ApiViews {
    private ApiViews() {}

    public record PageResult<T>(List<T> items, long total, long page, long size) {}

    public record UserView(String id, String username, String role, String timezone, String sceneId, boolean mustChangePassword) {}

    public record TokenView(String accessToken, String refreshToken, int expiresIn, UserView user) {}

    public record SceneView(String id, String code, String name, String description, boolean enabled, int sortOrder, int version) {}

    public record KnowledgeView(String id, String sceneId, String parentId, String name, String code, String description, boolean enabled, int version) {}

    public record AttachmentView(String id, String mime) {}

    public record ScheduleView(
            String id, String questionId, String dueOn, BigDecimal easeFactor, int repetitions, int intervalDays,
            int consecutiveCorrect, int lapses, String status, int version, boolean archived
    ) {}

    public record CitationView(String documentId, String documentTitle, String chunkId, String chromaId, String quote, BigDecimal score) {}

    public record ExplanationView(
            String id, String mode, String provider, String retrievalMode, String content, String createdAt, List<CitationView> citations
    ) {}

    public record QuestionView(
            String id, String sceneId, String sceneName, String source, String questionType, String stem,
            List<OptionChecks.OptionItem> options, String standardAnswer, String answerSource, String answerEvidence,
            String userAnalysis, String status, String parseNote, boolean demoMark, int version,
            List<KnowledgeView> knowledgePoints, AttachmentView attachment, ScheduleView schedule,
            ExplanationView latestExplanation, String createdAt, String updatedAt
    ) {}

    public record QuestionListItem(
            String id, String sceneId, String sceneName, String source, String questionType, String stem,
            String status, boolean demoMark, int version, boolean hasStandardAnswer, String updatedAt
    ) {}

    public record TodayItem(
            String scheduleId, String questionId, String questionType, String stem, List<OptionChecks.OptionItem> options,
            boolean hasStandardAnswer, String dueOn, int version, int intervalDays, BigDecimal easeFactor, String sessionId
    ) {}

    public record AttemptView(
            String id, boolean replay, String mode, Integer correct, int quality, String dueOn, int intervalDays,
            BigDecimal easeFactor, int repetitions, boolean archived, int version, String standardAnswer
    ) {}

    public record TaskView(String id, String action, String status, int attemptCount, String errorCode, String errorMessage, String updatedAt) {}

    public record Overview(
            long questionTotal, long pendingConfirm, long confirmed, long mastered, long dueToday,
            long objectiveAttempts, long objectiveCorrect, Double objectiveAccuracy, long reviewsToday
    ) {}

    public record TrendPoint(String date, long reviews, long objectiveAttempts, long objectiveCorrect) {}

    public record KnowledgeStat(String knowledgePointId, String name, long objectiveAttempts, long objectiveCorrect) {}

    public record NoticeView(String id, String title, String body, String type, boolean read, String createdAt) {}

    public record BankView(
            String id, String sceneId, String questionType, String stem, List<OptionChecks.OptionItem> options,
            String standardAnswer, String analysis, boolean enabled, int version, List<String> knowledgePointIds
    ) {}

    public record DocumentView(
            String id, String sceneId, String title, String status, boolean authorized, String embeddingProvider,
            int chunkCount, String errorMessage, int version, String updatedAt
    ) {}

    public record AuditView(String id, String actorId, String action, String targetType, String targetId, String detail, String ip, String createdAt) {}

    public record SimilarView(String source, String id, String stem, double score, String reason, String retrievalMode) {}

    public record AiStatus(String llmMode, String embeddingMode, boolean embeddingSemantic, String message) {}
}
