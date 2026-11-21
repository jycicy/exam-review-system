package com.examreview.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.examreview.ai.AiGateway;
import com.examreview.ai.AiModels;
import com.examreview.common.BizException;
import com.examreview.common.Utc;
import com.examreview.config.AppProperties;
import com.examreview.entity.IndexTask;
import com.examreview.entity.KbChunk;
import com.examreview.entity.KbDocument;
import com.examreview.entity.ParseTask;
import com.examreview.entity.Question;
import com.examreview.entity.QuestionAttachment;
import com.examreview.mapper.AttachmentMapper;
import com.examreview.mapper.ChunkMapper;
import com.examreview.mapper.DocumentMapper;
import com.examreview.mapper.IndexTaskMapper;
import com.examreview.mapper.ParseTaskMapper;
import com.examreview.mapper.QuestionMapper;
import com.examreview.reviewalg.AnswerGrader;
import com.examreview.reviewalg.OptionChecks;
import com.examreview.support.FileStore;
import com.examreview.support.Support;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

@Component
public class TaskWorker {
    private final AppProperties properties;
    private final ParseTaskMapper parseTaskMapper;
    private final QuestionMapper questionMapper;
    private final AttachmentMapper attachmentMapper;
    private final IndexTaskMapper indexTaskMapper;
    private final DocumentMapper documentMapper;
    private final ChunkMapper chunkMapper;
    private final AiGateway aiGateway;
    private final FileStore fileStore;
    private final Support support;
    private final NotifyService notifyService;

    public TaskWorker(AppProperties properties, ParseTaskMapper parseTaskMapper, QuestionMapper questionMapper, AttachmentMapper attachmentMapper,
                      IndexTaskMapper indexTaskMapper, DocumentMapper documentMapper, ChunkMapper chunkMapper, AiGateway aiGateway,
                      FileStore fileStore, Support support, NotifyService notifyService) {
        this.properties = properties;
        this.parseTaskMapper = parseTaskMapper;
        this.questionMapper = questionMapper;
        this.attachmentMapper = attachmentMapper;
        this.indexTaskMapper = indexTaskMapper;
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.aiGateway = aiGateway;
        this.fileStore = fileStore;
        this.support = support;
        this.notifyService = notifyService;
    }

    @Scheduled(fixedDelayString = "${app.worker.delay-ms:2000}")
    public void poll() {
        if (!properties.worker().enabled()) {
            return;
        }
        recoverParse();
        processOneParse();
        recoverIndex();
        processOneIndex();
    }

    public void processOneParse() {
        ParseTask task = parseTaskMapper.selectOne(Wrappers.<ParseTask>lambdaQuery().eq(ParseTask::getStatus, "PENDING")
                .le(ParseTask::getNextRunAt, Utc.now()).orderByAsc(ParseTask::getId).last("limit 1"));
        if (task == null || !claimParse(task.getId())) {
            return;
        }
        task = parseTaskMapper.selectById(task.getId());
        try {
            Question question = questionMapper.selectById(task.getQuestionId());
            QuestionAttachment attachment = attachmentMapper.selectOne(Wrappers.<QuestionAttachment>lambdaQuery()
                    .eq(QuestionAttachment::getQuestionId, task.getQuestionId()).last("limit 1"));
            if (question == null || attachment == null) {
                finishParse(task, "FAILED", "NOT_FOUND", "题目或附件不存在");
                return;
            }
            byte[] bytes = fileStore.read(attachment.getStoredPath());
            AiModels.ParseResult result = aiGateway.parse(new AiModels.ParseRequest(task.getId(), Base64.getEncoder().encodeToString(bytes), attachment.getMime(), ""));
            if (!"PARSING".equals(question.getStatus())) {
                finishParse(task, "SUCCEEDED", null, "用户已校正，未覆盖");
                return;
            }
            applyParse(question, result);
            questionMapper.updateById(question);
            finishParse(task, "SUCCEEDED", null, result.mode());
            notifyService.once(question.getUserId(), "截图解析结束", result.disclaimer() == null ? "请核对题目，系统没有在缺少依据时填写答案。" : result.disclaimer(),
                    "PARSE", "parse:" + task.getId(), "QUESTION", question.getId());
        } catch (RuntimeException ex) {
            retryParse(task, ex);
        }
    }

    public void processOneIndex() {
        IndexTask task = indexTaskMapper.selectOne(Wrappers.<IndexTask>lambdaQuery().eq(IndexTask::getStatus, "PENDING")
                .le(IndexTask::getNextRunAt, Utc.now()).orderByAsc(IndexTask::getId).last("limit 1"));
        if (task == null || !claimIndex(task.getId())) {
            return;
        }
        task = indexTaskMapper.selectById(task.getId());
        try {
            if ("DELETE".equals(task.getAction())) {
                deleteVectors(task);
            } else {
                indexDocument(task);
            }
        } catch (RuntimeException ex) {
            retryIndex(task, ex);
        }
    }

    private void applyParse(Question question, AiModels.ParseResult result) {
        String visible = result.visibleText() == null ? "" : result.visibleText();
        String answer = result.answer();
        String evidence = result.answerEvidence();
        if (answer == null || answer.isBlank() || evidence == null || evidence.isBlank() || !visible.contains(evidence)) {
            answer = null;
            evidence = null;
        }
        String type = result.questionType() == null ? "SINGLE" : result.questionType();
        if (!List.of("SINGLE", "MULTIPLE", "JUDGE").contains(type)) {
            type = "SINGLE";
        }
        List<OptionChecks.OptionItem> options = List.of();
        try {
            if (result.options() != null) {
                options = OptionChecks.normalize(type, result.options().stream().map(item -> new OptionChecks.OptionItem(item.key(), item.text())).toList(), null);
            } else if ("JUDGE".equals(type)) {
                options = OptionChecks.normalize(type, List.of(), null);
            }
        } catch (RuntimeException ex) {
            options = "JUDGE".equals(type) ? OptionChecks.normalize("JUDGE", List.of(), null) : List.of();
        }
        String stem = result.stem() == null || result.stem().isBlank() ? "（请手工填写题干）" : result.stem().trim();
        question.setQuestionType(type);
        question.setStem(stem.length() > 4000 ? stem.substring(0, 4000) : stem);
        question.setOptionsJson(support.optionsJson(options));
        question.setStandardAnswer(answer == null ? null : AnswerGrader.normalize(type, answer));
        question.setAnswerSource(answer == null ? null : "PARSE_EVIDENCE");
        question.setAnswerEvidence(evidence);
        question.setStatus("PENDING_CONFIRM");
        question.setParseNote(Support.clip(result.disclaimer(), 500));
        if ("demo".equals(result.mode())) {
            question.setDemoMark(1);
        }
    }

    private void indexDocument(IndexTask task) {
        KbDocument document = documentMapper.selectById(task.getDocumentId());
        if (document == null || "DELETED".equals(document.getStatus())) {
            finishIndex(task, "FAILED", "NOT_FOUND", "文档不存在");
            return;
        }
        String text = fileStore.readText(document.getStoredPath());
        AiModels.IndexResult result = aiGateway.index(new AiModels.IndexRequest(document.getId(), document.getSceneId(), document.getTitle(), text));
        chunkMapper.delete(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocumentId, document.getId()));
        if (result.chunks() != null) {
            for (AiModels.Chunk chunk : result.chunks()) {
                KbChunk row = new KbChunk();
                row.setDocumentId(document.getId());
                row.setChunkIndex(chunk.chunkIndex());
                row.setChromaId(chunk.chromaId());
                row.setContent(chunk.content());
                row.setTokenCount(chunk.tokenCount());
                chunkMapper.insert(row);
            }
        }
        document.setStatus("INDEXED");
        document.setEmbeddingProvider(result.embeddingMode());
        document.setChunkCount(result.chunks() == null ? 0 : result.chunks().size());
        document.setErrorMessage(null);
        documentMapper.updateById(document);
        finishIndex(task, "SUCCEEDED", null, result.embeddingMode());
        notifyService.once(document.getCreatedBy(), "知识文档已索引", document.getTitle() + " 已写入向量库。嵌入方式：" + result.embeddingMode(),
                "INDEX", "index:" + task.getId(), "DOCUMENT", document.getId());
    }

    private void deleteVectors(IndexTask task) {
        KbDocument document = documentMapper.selectById(task.getDocumentId());
        if (document == null) {
            finishIndex(task, "FAILED", "NOT_FOUND", "文档不存在");
            return;
        }
        List<String> ids = chunkMapper.selectList(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocumentId, document.getId()))
                .stream().map(KbChunk::getChromaId).toList();
        aiGateway.deleteIndex(new AiModels.DeleteRequest(document.getId(), ids));
        chunkMapper.delete(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocumentId, document.getId()));
        fileStore.deleteQuietly(document.getStoredPath());
        document.setStatus("DELETED");
        document.setDeletedAt(Utc.now());
        document.setChunkCount(0);
        document.setStoredPath("");
        documentMapper.updateById(document);
        finishIndex(task, "SUCCEEDED", null, "deleted");
    }

    private void retryParse(ParseTask task, RuntimeException ex) {
        String message = ex instanceof BizException biz ? biz.getMessage() : "解析失败";
        int attempts = task.getAttemptCount() == null ? 1 : task.getAttemptCount();
        int max = task.getMaxAttempts() == null ? properties.worker().maxAttempts() : task.getMaxAttempts();
        if (attempts >= max) {
            finishParse(task, "FAILED", "AI_FAILED", message);
            Question question = questionMapper.selectById(task.getQuestionId());
            if (question != null && "PARSING".equals(question.getStatus())) {
                question.setStatus("PENDING_CONFIRM");
                question.setParseNote(Support.clip(message, 500));
                questionMapper.updateById(question);
            }
            if (question != null) {
                notifyService.once(question.getUserId(), "截图解析失败", message + " 可以改为手工填写，系统没有猜测答案。",
                        "PARSE", "parse-fail:" + task.getId(), "QUESTION", question.getId());
            }
            return;
        }
        task.setStatus("PENDING");
        task.setErrorCode("RETRY");
        task.setErrorMessage(Support.clip(message, 500));
        task.setNextRunAt(Utc.now().plusSeconds(15L * attempts));
        parseTaskMapper.updateById(task);
    }

    private void retryIndex(IndexTask task, RuntimeException ex) {
        String message = ex instanceof BizException biz ? biz.getMessage() : "索引失败";
        int attempts = task.getAttemptCount() == null ? 1 : task.getAttemptCount();
        int max = task.getMaxAttempts() == null ? 3 : task.getMaxAttempts();
        if (attempts >= max) {
            finishIndex(task, "FAILED", "AI_FAILED", message);
            KbDocument document = documentMapper.selectById(task.getDocumentId());
            if (document != null && !"DELETED".equals(document.getStatus())) {
                document.setStatus("FAILED");
                document.setErrorMessage(Support.clip(message, 500));
                documentMapper.updateById(document);
                notifyService.once(document.getCreatedBy(), "索引失败", document.getTitle() + "：" + message,
                        "INDEX", "index-fail:" + task.getId(), "DOCUMENT", document.getId());
            }
            return;
        }
        task.setStatus("PENDING");
        task.setErrorCode("RETRY");
        task.setErrorMessage(Support.clip(message, 500));
        task.setNextRunAt(Utc.now().plusSeconds(15L * attempts));
        indexTaskMapper.updateById(task);
    }

    private boolean claimParse(long id) {
        return parseTaskMapper.update(null, Wrappers.<ParseTask>lambdaUpdate()
                .eq(ParseTask::getId, id).eq(ParseTask::getStatus, "PENDING")
                .set(ParseTask::getStatus, "RUNNING").set(ParseTask::getStartedAt, Utc.now())
                .set(ParseTask::getUpdatedAt, Utc.now()).setSql("attempt_count = attempt_count + 1")) == 1;
    }

    private boolean claimIndex(long id) {
        return indexTaskMapper.update(null, Wrappers.<IndexTask>lambdaUpdate()
                .eq(IndexTask::getId, id).eq(IndexTask::getStatus, "PENDING")
                .set(IndexTask::getStatus, "RUNNING").set(IndexTask::getStartedAt, Utc.now())
                .set(IndexTask::getUpdatedAt, Utc.now()).setSql("attempt_count = attempt_count + 1")) == 1;
    }

    private void recoverParse() {
        LocalDateTime deadline = Utc.now().minusSeconds(properties.worker().timeoutSeconds());
        List<ParseTask> stuck = parseTaskMapper.selectList(Wrappers.<ParseTask>lambdaQuery().eq(ParseTask::getStatus, "RUNNING").lt(ParseTask::getStartedAt, deadline));
        for (ParseTask task : stuck) {
            retryParse(task, new BizException(com.examreview.common.ErrorCode.AI_UNAVAILABLE, "解析超时"));
        }
    }

    private void recoverIndex() {
        LocalDateTime deadline = Utc.now().minusSeconds(properties.worker().timeoutSeconds());
        List<IndexTask> stuck = indexTaskMapper.selectList(Wrappers.<IndexTask>lambdaQuery().eq(IndexTask::getStatus, "RUNNING").lt(IndexTask::getStartedAt, deadline));
        for (IndexTask task : stuck) {
            retryIndex(task, new BizException(com.examreview.common.ErrorCode.AI_UNAVAILABLE, "索引超时"));
        }
    }

    private void finishParse(ParseTask task, String status, String code, String message) {
        task.setStatus(status);
        task.setErrorCode(code);
        task.setErrorMessage(Support.clip(message, 500));
        task.setFinishedAt(Utc.now());
        parseTaskMapper.updateById(task);
    }

    private void finishIndex(IndexTask task, String status, String code, String message) {
        task.setStatus(status);
        task.setErrorCode(code);
        task.setErrorMessage(Support.clip(message, 500));
        task.setFinishedAt(Utc.now());
        indexTaskMapper.updateById(task);
    }
}
