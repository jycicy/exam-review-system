package com.examreview.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.examreview.ai.AiGateway;
import com.examreview.ai.AiModels;
import com.examreview.api.ApiViews.AttachmentView;
import com.examreview.api.ApiViews.CitationView;
import com.examreview.api.ApiViews.ExplanationView;
import com.examreview.api.ApiViews.KnowledgeView;
import com.examreview.api.ApiViews.PageResult;
import com.examreview.api.ApiViews.QuestionListItem;
import com.examreview.api.ApiViews.QuestionView;
import com.examreview.api.ApiViews.ScheduleView;
import com.examreview.api.ApiViews.SimilarView;
import com.examreview.api.ApiViews.TaskView;
import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import com.examreview.common.Utc;
import com.examreview.entity.AiExplanation;
import com.examreview.entity.ExplanationCitation;
import com.examreview.entity.KbChunk;
import com.examreview.entity.KbDocument;
import com.examreview.entity.KnowledgePoint;
import com.examreview.entity.LearningScene;
import com.examreview.entity.ParseTask;
import com.examreview.entity.Question;
import com.examreview.entity.QuestionAttachment;
import com.examreview.entity.UserAccount;
import com.examreview.entity.ReviewSchedule;
import com.examreview.mapper.AttachmentMapper;
import com.examreview.mapper.BankMapper;
import com.examreview.mapper.ChunkMapper;
import com.examreview.mapper.CitationMapper;
import com.examreview.mapper.DocumentMapper;
import com.examreview.mapper.ExplanationMapper;
import com.examreview.mapper.KnowledgePointMapper;
import com.examreview.mapper.LinkMapper;
import com.examreview.mapper.ParseTaskMapper;
import com.examreview.mapper.QuestionMapper;
import com.examreview.mapper.SceneMapper;
import com.examreview.mapper.ScheduleMapper;
import com.examreview.mapper.UserMapper;
import com.examreview.reviewalg.AnswerGrader;
import com.examreview.reviewalg.CitationBinder;
import com.examreview.reviewalg.OptionChecks;
import com.examreview.security.AuthHolder;
import com.examreview.security.LoginUser;
import com.examreview.support.FileStore;
import com.examreview.support.Support;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class QuestionService {
    private final QuestionMapper questionMapper;
    private final AttachmentMapper attachmentMapper;
    private final ParseTaskMapper parseTaskMapper;
    private final SceneMapper sceneMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final LinkMapper linkMapper;
    private final ScheduleMapper scheduleMapper;
    private final ExplanationMapper explanationMapper;
    private final CitationMapper citationMapper;
    private final DocumentMapper documentMapper;
    private final ChunkMapper chunkMapper;
    private final BankMapper bankMapper;
    private final UserMapper userMapper;
    private final Support support;
    private final FileStore fileStore;
    private final AuditService auditService;
    private final AiGateway aiGateway;
    private final QuestionVersionService questionVersionService;
    private final com.examreview.common.AppClock appClock;

    public QuestionService(QuestionMapper questionMapper, AttachmentMapper attachmentMapper, ParseTaskMapper parseTaskMapper,
                           SceneMapper sceneMapper, KnowledgePointMapper knowledgePointMapper, LinkMapper linkMapper,
                           ScheduleMapper scheduleMapper, ExplanationMapper explanationMapper, CitationMapper citationMapper,
                           DocumentMapper documentMapper, ChunkMapper chunkMapper, BankMapper bankMapper, UserMapper userMapper, Support support,
                           FileStore fileStore, AuditService auditService, AiGateway aiGateway,
                           QuestionVersionService questionVersionService, com.examreview.common.AppClock appClock) {
        this.questionMapper = questionMapper;
        this.attachmentMapper = attachmentMapper;
        this.parseTaskMapper = parseTaskMapper;
        this.sceneMapper = sceneMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.linkMapper = linkMapper;
        this.scheduleMapper = scheduleMapper;
        this.explanationMapper = explanationMapper;
        this.citationMapper = citationMapper;
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.bankMapper = bankMapper;
        this.userMapper = userMapper;
        this.support = support;
        this.fileStore = fileStore;
        this.auditService = auditService;
        this.aiGateway = aiGateway;
        this.questionVersionService = questionVersionService;
        this.appClock = appClock;
    }

    @Transactional
    public QuestionView createManual(long sceneId, String questionType, String stem, List<OptionChecks.OptionItem> options,
                                     String standardAnswer, String userAnalysis, boolean demoMark) {
        LoginUser user = AuthHolder.require();
        LearningScene scene = enabledScene(sceneId);
        String cleanStem = requireStem(stem);
        List<OptionChecks.OptionItem> normalized = OptionChecks.normalize(questionType, options, standardAnswer);
        Question question = baseQuestion(user.id(), scene.getId(), "MANUAL", questionType, cleanStem, normalized, demoMark || cleanStem.contains("演示数据"));
        question.setOptionsJson(support.optionsJson(normalized));
        applyUserAnswer(question, questionType, standardAnswer);
        question.setUserAnalysis(Support.clip(userAnalysis, 4000));
        question.setStatus("PENDING_CONFIRM");
        questionMapper.insert(question);
        questionVersionService.capture(question);
        auditService.record(user.id(), "QUESTION_CREATE", "QUESTION", question.getId(), "manual");
        return detail(question.getId());
    }

    @Transactional
    public QuestionView createScreenshot(long sceneId, String originalName, byte[] bytes) {
        LoginUser user = AuthHolder.require();
        LearningScene scene = enabledScene(sceneId);
        if (bytes == null || bytes.length == 0 || bytes.length > 5 * 1024 * 1024) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请上传 5MB 以内的图片");
        }
        String mime = Support.imageMime(bytes);
        if (mime == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只接受 JPEG、PNG 或 WEBP");
        }
        Question question = baseQuestion(user.id(), scene.getId(), "SCREENSHOT", "SINGLE", "（等待解析）", List.of(), false);
        question.setStatus("PARSING");
        question.setParseNote("截图已保存，等待解析。未配置模型时不会猜测答案。");
        questionMapper.insert(question);
        String ext = switch (mime) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        QuestionAttachment attachment = new QuestionAttachment();
        attachment.setQuestionId(question.getId());
        attachment.setUserId(user.id());
        attachment.setOriginalName(Support.clip(originalName == null ? "upload" : originalName, 200));
        attachment.setStoredPath(fileStore.save(user.id(), bytes, ext));
        attachment.setMime(mime);
        attachment.setSizeBytes((long) bytes.length);
        attachment.setSha256(Support.sha256(bytes));
        attachmentMapper.insert(attachment);
        ParseTask task = new ParseTask();
        task.setQuestionId(question.getId());
        task.setUserId(user.id());
        task.setStatus("PENDING");
        task.setAttemptCount(0);
        task.setMaxAttempts(3);
        task.setNextRunAt(Utc.now());
        parseTaskMapper.insert(task);
        auditService.record(user.id(), "QUESTION_UPLOAD", "QUESTION", question.getId(), mime);
        return detail(question.getId());
    }

    public PageResult<QuestionListItem> page(String status, Long sceneId, String keyword, long page, long size) {
        LoginUser user = AuthHolder.require();
        long current = Math.max(page, 1);
        long pageSize = size < 1 ? 10 : Math.min(size, 50);
        String word = keyword == null ? "" : keyword.replace("%", "").replace("_", "").trim();
        if (word.length() > 40) {
            word = word.substring(0, 40);
        }
        var query = Wrappers.<Question>lambdaQuery().eq(Question::getUserId, user.id());
        if (status != null && !status.isBlank()) {
            query.eq(Question::getStatus, status);
        }
        if (sceneId != null) {
            query.eq(Question::getSceneId, sceneId);
        }
        if (!word.isEmpty()) {
            query.like(Question::getStem, word);
        }
        query.orderByDesc(Question::getUpdatedAt);
        Page<Question> result = questionMapper.selectPage(new Page<>(current, pageSize), query);
        List<QuestionListItem> items = result.getRecords().stream().map(question -> new QuestionListItem(
                Support.sid(question.getId()), Support.sid(question.getSceneId()), sceneName(question.getSceneId()),
                question.getSource(), question.getQuestionType(), question.getStem(), question.getStatus(),
                question.getDemoMark() != null && question.getDemoMark() == 1, question.getVersion(),
                question.getStandardAnswer() != null && !question.getStandardAnswer().isBlank(),
                Utc.text(question.getUpdatedAt())
        )).toList();
        return new PageResult<>(items, result.getTotal(), current, pageSize);
    }

    public QuestionView detail(long id) {
        return toView(own(id), true);
    }

    @Transactional
    public QuestionView update(long id, int version, long sceneId, String questionType, String stem,
                               List<OptionChecks.OptionItem> options, String standardAnswer, String userAnalysis) {
        Question question = own(id);
        assertVersion(question.getVersion(), version);
        if ("MASTERED".equals(question.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "已掌握的题目请先恢复再修改");
        }
        LearningScene scene = enabledScene(sceneId);
        List<OptionChecks.OptionItem> normalized = OptionChecks.normalize(questionType, options, standardAnswer);
        if (!Objects.equals(question.getSceneId(), scene.getId())) {
            linkMapper.deleteQuestionLinks(question.getId());
        }
        question.setSceneId(scene.getId());
        question.setQuestionType(questionType);
        question.setStem(requireStem(stem));
        question.setOptionsJson(support.optionsJson(normalized));
        question.setUserAnalysis(Support.clip(userAnalysis, 4000));
        applyUserAnswer(question, questionType, standardAnswer);
        if ("PARSING".equals(question.getStatus())) {
            question.setStatus("PENDING_CONFIRM");
            question.setParseNote("你已开始校正，后续解析结果不会覆盖。");
        }
        if (questionMapper.updateById(question) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        questionVersionService.capture(questionMapper.selectById(question.getId()));
        auditService.record(question.getUserId(), "QUESTION_UPDATE", "QUESTION", question.getId(), "version=" + version);
        return detail(id);
    }

    @Transactional
    public QuestionView confirm(long id, int version) {
        Question question = own(id);
        if ("CONFIRMED".equals(question.getStatus())) {
            return detail(id);
        }
        assertVersion(question.getVersion(), version);
        if (!"PENDING_CONFIRM".equals(question.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请先完成校正再确认");
        }
        requireReadyStem(question.getStem());
        OptionChecks.normalize(question.getQuestionType(), support.readOptions(question.getOptionsJson()), question.getStandardAnswer());
        question.setStatus("CONFIRMED");
        if (questionMapper.updateById(question) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        auditService.record(question.getUserId(), "QUESTION_CONFIRM", "QUESTION", question.getId(), "confirmed");
        return detail(id);
    }

    @Transactional
    public QuestionView tag(long id, int version, List<Long> knowledgePointIds) {
        Question question = own(id);
        assertVersion(question.getVersion(), version);
        if ("PARSING".equals(question.getStatus()) || "MASTERED".equals(question.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前状态不能标注知识点");
        }
        linkMapper.deleteQuestionLinks(id);
        if (knowledgePointIds != null) {
            for (Long knowledgeId : knowledgePointIds.stream().distinct().toList()) {
                KnowledgePoint point = knowledgePointMapper.selectById(knowledgeId);
                if (point == null || point.getEnabled() == null || point.getEnabled() != 1 || !question.getSceneId().equals(point.getSceneId())) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "知识点不属于当前场景或已停用");
                }
                linkMapper.insertQuestionLink(id, knowledgeId);
            }
        }
        if (questionMapper.updateById(question) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        return detail(id);
    }

    @Transactional
    public ExplanationView explain(long id) {
        Question question = own(id);
        if ("PARSING".equals(question.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "题目还在解析，请稍后再请求讲解");
        }
        List<KnowledgeView> points = knowledgeOf(id);
        AiModels.ExplainResult result = aiGateway.explain(new AiModels.ExplainRequest(
                question.getId(), question.getSceneId(), question.getStem(),
                support.readOptions(question.getOptionsJson()).stream().map(item -> new AiModels.Option(item.key(), item.text())).toList(),
                question.getStandardAnswer(), points.stream().map(KnowledgeView::name).toList(), ""
        ));
        Map<String, CitationBinder.KnownChunk> known = knownChunks(question.getSceneId());
        List<CitationBinder.BoundCitation> bound = CitationBinder.keep(result.citations(), known);
        String mode = result.mode() == null ? "no_evidence" : result.mode();
        String content = result.content() == null ? "" : result.content();
        if (bound.isEmpty() && !"no_evidence".equals(mode)) {
            mode = "no_evidence";
            content = "引用未能对应到已索引切片，已丢弃讲解正文，未猜测答案。";
        }
        AiExplanation explanation = new AiExplanation();
        explanation.setQuestionId(question.getId());
        explanation.setUserId(question.getUserId());
        explanation.setMode(mode);
        explanation.setProvider(result.provider() == null ? "none" : result.provider());
        explanation.setRetrievalMode(result.retrievalMode() == null ? "none" : result.retrievalMode());
        explanation.setContent(content);
        explanationMapper.insert(explanation);
        List<CitationView> citations = new ArrayList<>();
        for (CitationBinder.BoundCitation item : bound) {
            ExplanationCitation row = new ExplanationCitation();
            row.setExplanationId(explanation.getId());
            row.setDocumentId(item.documentId());
            row.setChunkId(item.chunkId());
            row.setChromaId(item.chromaId());
            row.setQuoteText(item.quote());
            row.setScore(BigDecimal.valueOf(item.score()));
            citationMapper.insert(row);
            citations.add(new CitationView(Support.sid(item.documentId()), item.documentTitle(), Support.sid(item.chunkId()),
                    item.chromaId(), item.quote(), row.getScore()));
        }
        auditService.record(question.getUserId(), "EXPLAIN", "QUESTION", question.getId(), "mode=" + mode);
        return new ExplanationView(Support.sid(explanation.getId()), mode, explanation.getProvider(), explanation.getRetrievalMode(),
                content, Utc.text(explanation.getCreatedAt()), citations);
    }

    public List<SimilarView> similar(long id) {
        Question question = own(id);
        List<AiModels.Candidate> candidates = new ArrayList<>();
        bankMapper.selectList(Wrappers.<com.examreview.entity.BankQuestion>lambdaQuery()
                        .eq(com.examreview.entity.BankQuestion::getSceneId, question.getSceneId())
                        .eq(com.examreview.entity.BankQuestion::getEnabled, 1)
                        .last("limit 30"))
                .forEach(bank -> candidates.add(new AiModels.Candidate("BANK", bank.getId(), bank.getStem(), List.of())));
        questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                        .eq(Question::getUserId, question.getUserId())
                        .eq(Question::getSceneId, question.getSceneId())
                        .ne(Question::getId, question.getId())
                        .last("limit 30"))
                .forEach(other -> candidates.add(new AiModels.Candidate("USER", other.getId(), other.getStem(), List.of())));
        if (candidates.isEmpty()) {
            return List.of();
        }
        AiModels.SimilarResult result = aiGateway.similar(new AiModels.SimilarRequest(
                question.getSceneId(), question.getStem(), knowledgeOf(id).stream().map(KnowledgeView::name).toList(), candidates));
        Map<String, String> stems = new HashMap<>();
        candidates.forEach(candidate -> stems.put(candidate.source() + ":" + candidate.id(), candidate.stem()));
        List<SimilarView> views = new ArrayList<>();
        if (result.items() != null) {
            for (AiModels.SimilarItem item : result.items()) {
                String stem = stems.get(item.source() + ":" + item.id());
                if (stem == null) {
                    continue;
                }
                views.add(new SimilarView(item.source(), Long.toString(item.id()), stem, item.score(), item.reason(), result.retrievalMode()));
            }
        }
        return views;
    }

    @Transactional
    public QuestionView archive(long id, int version) {
        Question question = own(id);
        assertVersion(question.getVersion(), version);
        if (!"CONFIRMED".equals(question.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只有已确认的题目可以归档");
        }
        question.setStatus("MASTERED");
        if (questionMapper.updateById(question) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        ReviewSchedule schedule = scheduleMapper.selectOne(Wrappers.<ReviewSchedule>lambdaQuery()
                .eq(ReviewSchedule::getUserId, question.getUserId()).eq(ReviewSchedule::getQuestionId, id));
        if (schedule == null || schedule.getConsecutiveCorrect() == null || schedule.getConsecutiveCorrect() < 5
                || schedule.getIntervalDays() == null || schedule.getIntervalDays() < 21) {
            throw new BizException(ErrorCode.BAD_REQUEST, "还没达到归档条件：连续成功至少 5 次，且间隔至少 21 天");
        }
        if ("ACTIVE".equals(schedule.getStatus())) {
            schedule.setStatus("MASTERED");
            schedule.setDueAt(null);
            schedule.setDueOn(null);
            scheduleMapper.updateById(schedule);
        }
        auditService.record(question.getUserId(), "ARCHIVE", "QUESTION", id, "soft");
        return detail(id);
    }

    @Transactional
    public QuestionView restore(long id, int version) {
        Question question = own(id);
        assertVersion(question.getVersion(), version);
        if (!"MASTERED".equals(question.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "题目不在掌握归档中");
        }
        question.setStatus("CONFIRMED");
        if (questionMapper.updateById(question) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        ReviewSchedule schedule = scheduleMapper.selectOne(Wrappers.<ReviewSchedule>lambdaQuery()
                .eq(ReviewSchedule::getUserId, question.getUserId()).eq(ReviewSchedule::getQuestionId, id));
        if (schedule != null) {
            java.time.Instant now = appClock.instant();
            schedule.setStatus("ACTIVE");
            schedule.setCycleCount((schedule.getCycleCount() == null ? 0 : schedule.getCycleCount()) + 1);
            schedule.setIntervalDays(0);
            schedule.setEaseMilli(com.examreview.reviewalg.ReviewAlgorithm.INITIAL_E);
            schedule.setEaseFactor(new java.math.BigDecimal("2.500"));
            schedule.setConsecutiveCorrect(0);
            schedule.setRepetitions(0);
            schedule.setDueAt(java.time.LocalDateTime.ofInstant(now, java.time.ZoneOffset.UTC));
            UserAccount owner = userMapper.selectById(question.getUserId());
            String zone = owner == null ? "Asia/Shanghai" : owner.getTimezone();
            schedule.setDueOn(com.examreview.common.LearningClock.today(zone, now));
            scheduleMapper.updateById(schedule);
        }
        auditService.record(question.getUserId(), "RESTORE", "QUESTION", id, "restored");
        return detail(id);
    }

    public record AttachmentPayload(byte[] bytes, String mime) {}

    public AttachmentPayload attachment(long id) {
        Question question = own(id);
        QuestionAttachment attachment = attachmentMapper.selectOne(Wrappers.<QuestionAttachment>lambdaQuery()
                .eq(QuestionAttachment::getQuestionId, question.getId()).eq(QuestionAttachment::getUserId, question.getUserId())
                .orderByDesc(QuestionAttachment::getId).last("limit 1"));
        if (attachment == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "附件不存在");
        }
        return new AttachmentPayload(fileStore.read(attachment.getStoredPath()), attachment.getMime());
    }

    public List<TaskView> tasks(long id) {
        Question question = own(id);
        return parseTaskMapper.selectList(Wrappers.<ParseTask>lambdaQuery().eq(ParseTask::getQuestionId, question.getId())
                        .eq(ParseTask::getUserId, question.getUserId()).orderByDesc(ParseTask::getId))
                .stream().map(task -> new TaskView(Support.sid(task.getId()), "PARSE", task.getStatus(),
                        task.getAttemptCount() == null ? 0 : task.getAttemptCount(), task.getErrorCode(), task.getErrorMessage(),
                        Utc.text(task.getUpdatedAt()))).toList();
    }

    public byte[] imageOf(Question question) {
        QuestionAttachment attachment = attachmentMapper.selectOne(Wrappers.<QuestionAttachment>lambdaQuery()
                .eq(QuestionAttachment::getQuestionId, question.getId()).last("limit 1"));
        if (attachment == null) {
            return new byte[0];
        }
        return fileStore.read(attachment.getStoredPath());
    }

    private Question own(long id) {
        LoginUser user = AuthHolder.require();
        Question question = questionMapper.selectById(id);
        if (question == null || !user.id().equals(question.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "题目不存在");
        }
        return question;
    }

    private LearningScene enabledScene(long sceneId) {
        LearningScene scene = sceneMapper.selectById(sceneId);
        if (scene == null || scene.getEnabled() == null || scene.getEnabled() != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "学习场景不可用");
        }
        return scene;
    }

    private static Question baseQuestion(long userId, long sceneId, String source, String type, String stem,
                                         List<OptionChecks.OptionItem> options, boolean demo) {
        Question question = new Question();
        question.setUserId(userId);
        question.setSceneId(sceneId);
        question.setSource(source);
        question.setQuestionType(type);
        question.setStem(stem);
        question.setDemoMark(demo ? 1 : 0);
        question.setOptionsJson("[]");
        return question;
    }

    private void applyUserAnswer(Question question, String type, String standardAnswer) {
        if (standardAnswer == null || standardAnswer.isBlank()) {
            question.setStandardAnswer(null);
            question.setAnswerSource(null);
            question.setAnswerEvidence(null);
            question.setOptionsJson(support.optionsJson(OptionChecks.normalize(type, support.readOptions(question.getOptionsJson()).isEmpty()
                    ? null : support.readOptions(question.getOptionsJson()), null)));
            return;
        }
        List<OptionChecks.OptionItem> options = OptionChecks.normalize(type, currentOptions(question, type), standardAnswer);
        question.setOptionsJson(support.optionsJson(options));
        question.setStandardAnswer(AnswerGrader.normalize(type, standardAnswer));
        question.setAnswerSource("USER");
        question.setAnswerEvidence(null);
    }

    private List<OptionChecks.OptionItem> currentOptions(Question question, String type) {
        if ("JUDGE".equals(type)) {
            return List.of();
        }
        if (question.getOptionsJson() == null) {
            return List.of();
        }
        return support.readOptions(question.getOptionsJson());
    }

    private static String requireStem(String stem) {
        String value = stem == null ? "" : stem.trim();
        if (value.isEmpty() || value.length() > 4000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "题干不能为空，且不超过 4000 字");
        }
        return value;
    }

    private static void requireReadyStem(String stem) {
        if (stem == null || stem.isBlank() || stem.contains("未读取图片") || stem.contains("请手工填写") || "（等待解析）".equals(stem)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请先把题干改成真实题目再确认");
        }
    }

    private static void assertVersion(Integer actual, int expected) {
        if (actual == null || actual != expected) {
            throw new BizException(ErrorCode.CONFLICT);
        }
    }

    private String sceneName(long sceneId) {
        LearningScene scene = sceneMapper.selectById(sceneId);
        return scene == null ? "" : scene.getName();
    }

    private QuestionView toView(Question question, boolean withAnswer) {
        QuestionAttachment attachment = attachmentMapper.selectOne(Wrappers.<QuestionAttachment>lambdaQuery()
                .eq(QuestionAttachment::getQuestionId, question.getId()).last("limit 1"));
        ReviewSchedule schedule = scheduleMapper.selectOne(Wrappers.<ReviewSchedule>lambdaQuery()
                .eq(ReviewSchedule::getQuestionId, question.getId()).eq(ReviewSchedule::getUserId, question.getUserId()));
        return new QuestionView(
                Support.sid(question.getId()), Support.sid(question.getSceneId()), sceneName(question.getSceneId()),
                question.getSource(), question.getQuestionType(), question.getStem(), support.readOptions(question.getOptionsJson()),
                withAnswer ? question.getStandardAnswer() : null, question.getAnswerSource(), question.getAnswerEvidence(),
                question.getUserAnalysis(), question.getStatus(), question.getParseNote(),
                question.getDemoMark() != null && question.getDemoMark() == 1, question.getVersion() == null ? 1 : question.getVersion(),
                knowledgeOf(question.getId()),
                attachment == null ? null : new AttachmentView(Support.sid(attachment.getId()), attachment.getMime()),
                schedule == null ? null : scheduleView(schedule),
                latestExplanation(question.getId()), Utc.text(question.getCreatedAt()), Utc.text(question.getUpdatedAt())
        );
    }

    private List<KnowledgeView> knowledgeOf(long questionId) {
        List<Long> ids = linkMapper.questionKnowledgeIds(questionId);
        if (ids.isEmpty()) {
            return List.of();
        }
        return knowledgePointMapper.selectBatchIds(ids).stream().map(CatalogService::knowledgeView).toList();
    }

    private ExplanationView latestExplanation(long questionId) {
        AiExplanation explanation = explanationMapper.selectOne(Wrappers.<AiExplanation>lambdaQuery()
                .eq(AiExplanation::getQuestionId, questionId).orderByDesc(AiExplanation::getId).last("limit 1"));
        if (explanation == null) {
            return null;
        }
        List<CitationView> citations = citationMapper.selectList(Wrappers.<ExplanationCitation>lambdaQuery()
                        .eq(ExplanationCitation::getExplanationId, explanation.getId()))
                .stream().map(row -> new CitationView(Support.sid(row.getDocumentId()), titleOf(row.getDocumentId()),
                        Support.sid(row.getChunkId()), row.getChromaId(), row.getQuoteText(), row.getScore())).toList();
        return new ExplanationView(Support.sid(explanation.getId()), explanation.getMode(), explanation.getProvider(),
                explanation.getRetrievalMode(), explanation.getContent(), Utc.text(explanation.getCreatedAt()), citations);
    }

    private String titleOf(long documentId) {
        KbDocument document = documentMapper.selectById(documentId);
        return document == null ? "" : document.getTitle();
    }

    private Map<String, CitationBinder.KnownChunk> knownChunks(long sceneId) {
        List<KbDocument> documents = documentMapper.selectList(Wrappers.<KbDocument>lambdaQuery()
                .eq(KbDocument::getSceneId, sceneId).eq(KbDocument::getStatus, "INDEXED").eq(KbDocument::getAuthorized, 1));
        Map<String, CitationBinder.KnownChunk> known = new HashMap<>();
        for (KbDocument document : documents) {
            for (KbChunk chunk : chunkMapper.selectList(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocumentId, document.getId()))) {
                known.put(chunk.getChromaId(), new CitationBinder.KnownChunk(chunk.getId(), document.getId(), chunk.getChromaId(), chunk.getContent(), document.getTitle()));
            }
        }
        return known;
    }

    static ScheduleView scheduleView(ReviewSchedule schedule) {
        boolean archived = "MASTERED".equals(schedule.getStatus());
        java.math.BigDecimal ease = schedule.getEaseMilli() == null
                ? schedule.getEaseFactor()
                : java.math.BigDecimal.valueOf(schedule.getEaseMilli(), 3);
        return new ScheduleView(Support.sid(schedule.getId()), Support.sid(schedule.getQuestionId()),
                schedule.getDueOn() == null ? null : schedule.getDueOn().toString(), ease,
                schedule.getRepetitions() == null ? 0 : schedule.getRepetitions(),
                schedule.getIntervalDays() == null ? 0 : schedule.getIntervalDays(),
                schedule.getConsecutiveCorrect() == null ? 0 : schedule.getConsecutiveCorrect(),
                schedule.getLapses() == null ? 0 : schedule.getLapses(),
                schedule.getStatus(), schedule.getVersion() == null ? 1 : schedule.getVersion(), archived);
    }

    public String imageBase64(Question question) {
        return Base64.getEncoder().encodeToString(imageOf(question));
    }
}
