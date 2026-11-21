package com.examreview.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.examreview.ai.AiGateway;
import com.examreview.ai.AiModels;
import com.examreview.api.ApiViews.AuditView;
import com.examreview.api.ApiViews.BankView;
import com.examreview.api.ApiViews.DocumentView;
import com.examreview.api.ApiViews.KnowledgeView;
import com.examreview.api.ApiViews.PageResult;
import com.examreview.api.ApiViews.SceneView;
import com.examreview.api.ApiViews.TaskView;
import com.examreview.api.ApiViews.UserView;
import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import com.examreview.common.Utc;
import com.examreview.entity.AuditLog;
import com.examreview.entity.BankQuestion;
import com.examreview.entity.IndexTask;
import com.examreview.entity.KbChunk;
import com.examreview.entity.KbDocument;
import com.examreview.entity.KnowledgePoint;
import com.examreview.entity.LearningScene;
import com.examreview.entity.UserAccount;
import com.examreview.mapper.AuditMapper;
import com.examreview.mapper.BankMapper;
import com.examreview.mapper.ChunkMapper;
import com.examreview.mapper.DocumentMapper;
import com.examreview.mapper.IndexTaskMapper;
import com.examreview.mapper.KnowledgePointMapper;
import com.examreview.mapper.LinkMapper;
import com.examreview.mapper.SceneMapper;
import com.examreview.mapper.UserMapper;
import com.examreview.reviewalg.OptionChecks;
import com.examreview.security.AuthHolder;
import com.examreview.support.FileStore;
import com.examreview.support.Support;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

@Service
public class AdminService {
    private final SceneMapper sceneMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final BankMapper bankMapper;
    private final LinkMapper linkMapper;
    private final DocumentMapper documentMapper;
    private final ChunkMapper chunkMapper;
    private final IndexTaskMapper indexTaskMapper;
    private final AuditMapper auditMapper;
    private final UserMapper userMapper;
    private final Support support;
    private final FileStore fileStore;
    private final AuditService auditService;
    private final NotifyService notifyService;
    private final AiGateway aiGateway;

    public AdminService(SceneMapper sceneMapper, KnowledgePointMapper knowledgePointMapper, BankMapper bankMapper, LinkMapper linkMapper,
                        DocumentMapper documentMapper, ChunkMapper chunkMapper, IndexTaskMapper indexTaskMapper, AuditMapper auditMapper,
                        UserMapper userMapper, Support support, FileStore fileStore, AuditService auditService, NotifyService notifyService,
                        AiGateway aiGateway) {
        this.sceneMapper = sceneMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.bankMapper = bankMapper;
        this.linkMapper = linkMapper;
        this.documentMapper = documentMapper;
        this.chunkMapper = chunkMapper;
        this.indexTaskMapper = indexTaskMapper;
        this.auditMapper = auditMapper;
        this.userMapper = userMapper;
        this.support = support;
        this.fileStore = fileStore;
        this.auditService = auditService;
        this.notifyService = notifyService;
        this.aiGateway = aiGateway;
    }

    public List<SceneView> scenes() {
        return sceneMapper.selectList(Wrappers.<LearningScene>lambdaQuery().orderByAsc(LearningScene::getSortOrder)).stream().map(CatalogService::sceneView).toList();
    }

    @Transactional
    public SceneView saveScene(Long id, Integer version, String code, String name, String description, boolean enabled, int sortOrder) {
        if (code == null || !code.matches("[A-Z0-9_]{2,32}") || name == null || name.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "场景编码用大写字母、数字或下划线，名称不能为空");
        }
        LearningScene scene = id == null ? new LearningScene() : sceneMapper.selectById(id);
        if (id != null && scene == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "场景不存在");
        }
        if (id != null && !Objects.equals(scene.getVersion(), version)) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        scene.setCode(code);
        scene.setName(name.trim());
        scene.setDescription(description == null ? "" : description.trim());
        scene.setEnabled(enabled ? 1 : 0);
        scene.setSortOrder(sortOrder);
        if (id == null) {
            sceneMapper.insert(scene);
        } else if (sceneMapper.updateById(scene) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        auditService.record(AuthHolder.require().id(), id == null ? "SCENE_CREATE" : "SCENE_UPDATE", "SCENE", scene.getId(), code);
        return CatalogService.sceneView(sceneMapper.selectById(scene.getId()));
    }

    public List<KnowledgeView> knowledge(Long sceneId) {
        var query = Wrappers.<KnowledgePoint>lambdaQuery().orderByAsc(KnowledgePoint::getId);
        if (sceneId != null) {
            query.eq(KnowledgePoint::getSceneId, sceneId);
        }
        return knowledgePointMapper.selectList(query).stream().map(CatalogService::knowledgeView).toList();
    }

    @Transactional
    public KnowledgeView saveKnowledge(Long id, Integer version, long sceneId, Long parentId, String name, String code, String description, boolean enabled) {
        if (sceneMapper.selectById(sceneId) == null || name == null || name.isBlank() || code == null || !code.matches("[a-z0-9_]{2,64}")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "知识点编码用小写字母、数字或下划线");
        }
        if (parentId != null) {
            KnowledgePoint parent = knowledgePointMapper.selectById(parentId);
            if (parent == null || !parent.getSceneId().equals(sceneId)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "上级知识点必须属于同一场景");
            }
        }
        KnowledgePoint point = id == null ? new KnowledgePoint() : knowledgePointMapper.selectById(id);
        if (id != null && point == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识点不存在");
        }
        if (id != null && !Objects.equals(point.getVersion(), version)) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        point.setSceneId(sceneId);
        point.setParentId(parentId);
        point.setName(name.trim());
        point.setCode(code);
        point.setDescription(description == null ? "" : description.trim());
        point.setEnabled(enabled ? 1 : 0);
        if (id == null) {
            knowledgePointMapper.insert(point);
        } else if (knowledgePointMapper.updateById(point) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        auditService.record(AuthHolder.require().id(), "KNOWLEDGE_SAVE", "KNOWLEDGE", point.getId(), code);
        return CatalogService.knowledgeView(knowledgePointMapper.selectById(point.getId()));
    }

    public List<BankView> bank(Long sceneId) {
        var query = Wrappers.<BankQuestion>lambdaQuery().orderByDesc(BankQuestion::getId);
        if (sceneId != null) {
            query.eq(BankQuestion::getSceneId, sceneId);
        }
        return bankMapper.selectList(query).stream().map(this::bankView).toList();
    }

    @Transactional
    public BankView saveBank(Long id, Integer version, long sceneId, String questionType, String stem, List<OptionChecks.OptionItem> options,
                             String standardAnswer, String analysis, boolean enabled, List<Long> knowledgePointIds) {
        if (stem == null || stem.isBlank() || standardAnswer == null || standardAnswer.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "可信题库必须有题干和标准答案");
        }
        List<OptionChecks.OptionItem> normalized = OptionChecks.normalize(questionType, options, standardAnswer);
        BankQuestion bank = id == null ? new BankQuestion() : bankMapper.selectById(id);
        if (id != null && bank == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "题库题目不存在");
        }
        if (id != null && !Objects.equals(bank.getVersion(), version)) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        bank.setSceneId(sceneId);
        bank.setQuestionType(questionType);
        bank.setStem(stem.trim());
        bank.setOptionsJson(support.optionsJson(normalized));
        bank.setStandardAnswer(com.examreview.reviewalg.AnswerGrader.normalize(questionType, standardAnswer));
        bank.setAnalysis(Support.clip(analysis, 4000));
        bank.setEnabled(enabled ? 1 : 0);
        if (id == null) {
            bank.setCreatedBy(AuthHolder.require().id());
            bankMapper.insert(bank);
        } else if (bankMapper.updateById(bank) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        linkMapper.deleteBankLinks(bank.getId());
        if (knowledgePointIds != null) {
            for (Long knowledgeId : knowledgePointIds.stream().distinct().toList()) {
                KnowledgePoint point = knowledgePointMapper.selectById(knowledgeId);
                if (point == null || !point.getSceneId().equals(sceneId)) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "题库知识点场景不匹配");
                }
                linkMapper.insertBankLink(bank.getId(), knowledgeId);
            }
        }
        auditService.record(AuthHolder.require().id(), "BANK_SAVE", "BANK", bank.getId(), "enabled=" + enabled);
        return bankView(bankMapper.selectById(bank.getId()));
    }

    @Transactional
    public DocumentView uploadDocument(long sceneId, String title, String originalName, byte[] bytes) {
        if (sceneMapper.selectById(sceneId) == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "场景不存在");
        }
        String name = originalName == null ? "note.md" : originalName.toLowerCase();
        boolean pdf = name.endsWith(".pdf");
        if (!pdf && (bytes == null || bytes.length == 0 || bytes.length > 512 * 1024)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文本知识文档需要在 512KB 以内");
        }
        if (!(pdf || name.endsWith(".txt") || name.endsWith(".md"))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只接受 txt、md，或可选中文字的 pdf");
        }
        String text = pdf ? com.examreview.support.PdfTexts.extract(bytes) : new String(bytes, StandardCharsets.UTF_8);
        if (!pdf && (text.indexOf('\0') >= 0 || text.isBlank())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文档必须是非空 UTF-8 文本");
        }
        byte[] stored = pdf ? text.getBytes(StandardCharsets.UTF_8) : bytes;
        long adminId = AuthHolder.require().id();
        KbDocument document = new KbDocument();
        document.setSceneId(sceneId);
        document.setTitle(title == null || title.isBlank() ? originalName : title.trim());
        document.setOriginalName(Support.clip(originalName, 200));
        document.setStoredPath(fileStore.save(adminId, stored, pdf || name.endsWith(".md") ? ".md" : ".txt"));
        document.setContentSha256(Support.sha256(stored));
        document.setStatus("UPLOADED");
        document.setAuthorized(1);
        document.setChunkCount(0);
        document.setCreatedBy(adminId);
        documentMapper.insert(document);
        createIndexTask(document.getId(), "INDEX");
        auditService.record(adminId, "DOC_UPLOAD", "DOCUMENT", document.getId(), document.getTitle());
        return documentView(document);
    }

    public List<DocumentView> documents() {
        return documentMapper.selectList(Wrappers.<KbDocument>lambdaQuery().orderByDesc(KbDocument::getId)).stream().map(this::documentView).toList();
    }

    @Transactional
    public DocumentView reindex(long id) {
        KbDocument document = documentMapper.selectById(id);
        if (document == null || "DELETED".equals(document.getStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "文档不存在");
        }
        Long running = indexTaskMapper.selectCount(Wrappers.<IndexTask>lambdaQuery().eq(IndexTask::getDocumentId, id)
                .in(IndexTask::getStatus, List.of("PENDING", "RUNNING")));
        if (running != null && running > 0) {
            throw new BizException(ErrorCode.CONFLICT, "已有索引任务在排队");
        }
        document.setStatus("UPLOADED");
        documentMapper.updateById(document);
        createIndexTask(id, "INDEX");
        auditService.record(AuthHolder.require().id(), "DOC_REINDEX", "DOCUMENT", id, "queued");
        return documentView(documentMapper.selectById(id));
    }

    @Transactional
    public DocumentView deleteDocument(long id) {
        KbDocument document = documentMapper.selectById(id);
        if (document == null || "DELETED".equals(document.getStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "文档不存在");
        }
        document.setStatus("DELETING");
        documentMapper.updateById(document);
        List<String> chromaIds = chunkMapper.selectList(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocumentId, id))
                .stream().map(KbChunk::getChromaId).toList();
        try {
            aiGateway.deleteIndex(new AiModels.DeleteRequest(id, chromaIds));
        } catch (BizException ex) {
            createIndexTask(id, "DELETE");
            throw ex;
        }
        chunkMapper.delete(Wrappers.<KbChunk>lambdaQuery().eq(KbChunk::getDocumentId, id));
        fileStore.deleteQuietly(document.getStoredPath());
        document.setStatus("DELETED");
        document.setDeletedAt(Utc.now());
        document.setChunkCount(0);
        document.setStoredPath("");
        documentMapper.updateById(document);
        auditService.record(AuthHolder.require().id(), "DOC_DELETE", "DOCUMENT", id, "vectors-removed");
        return documentView(documentMapper.selectById(id));
    }

    public List<TaskView> indexTasks() {
        return indexTaskMapper.selectList(Wrappers.<IndexTask>lambdaQuery().orderByDesc(IndexTask::getId).last("limit 100"))
                .stream().map(task -> new TaskView(Support.sid(task.getId()), task.getAction(), task.getStatus(),
                        task.getAttemptCount() == null ? 0 : task.getAttemptCount(), task.getErrorCode(), task.getErrorMessage(),
                        Utc.text(task.getUpdatedAt()))).toList();
    }

    public PageResult<AuditView> audit(long page, long size) {
        long current = Math.max(page, 1);
        long pageSize = size < 1 ? 20 : Math.min(size, 100);
        Page<AuditLog> result = auditMapper.selectPage(new Page<>(current, pageSize), Wrappers.<AuditLog>lambdaQuery().orderByDesc(AuditLog::getId));
        return new PageResult<>(result.getRecords().stream().map(row -> new AuditView(Support.sid(row.getId()), Support.sid(row.getActorId()),
                row.getAction(), row.getTargetType(), Support.sid(row.getTargetId()), row.getDetailText(), row.getIp(), Utc.text(row.getCreatedAt()))).toList(),
                result.getTotal(), current, pageSize);
    }

    @Transactional
    public int broadcast(Long userId, String title, String body) {
        if (title == null || title.isBlank() || body == null || body.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "通知标题和正文不能为空");
        }
        List<UserAccount> users = userId == null
                ? userMapper.selectList(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getStatus, "ACTIVE"))
                : List.of(requireUser(userId));
        for (UserAccount user : users) {
            notifyService.once(user.getId(), title.trim(), body.trim(), "ADMIN", null, "USER", user.getId());
        }
        auditService.record(AuthHolder.require().id(), "NOTICE_SEND", "USER", userId, "count=" + users.size());
        return users.size();
    }

    public List<UserView> users() {
        return userMapper.selectList(Wrappers.<UserAccount>lambdaQuery().orderByAsc(UserAccount::getId)).stream().map(AuthService::view).toList();
    }

    private UserAccount requireUser(long userId) {
        UserAccount user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private void createIndexTask(long documentId, String action) {
        IndexTask task = new IndexTask();
        task.setDocumentId(documentId);
        task.setAction(action);
        task.setStatus("PENDING");
        task.setAttemptCount(0);
        task.setMaxAttempts(3);
        task.setNextRunAt(Utc.now());
        indexTaskMapper.insert(task);
    }

    private BankView bankView(BankQuestion bank) {
        return new BankView(Support.sid(bank.getId()), Support.sid(bank.getSceneId()), bank.getQuestionType(), bank.getStem(),
                support.readOptions(bank.getOptionsJson()), bank.getStandardAnswer(), bank.getAnalysis(),
                bank.getEnabled() != null && bank.getEnabled() == 1, bank.getVersion() == null ? 1 : bank.getVersion(),
                linkMapper.bankKnowledgeIds(bank.getId()).stream().map(Support::sid).toList());
    }

    private DocumentView documentView(KbDocument document) {
        return new DocumentView(Support.sid(document.getId()), Support.sid(document.getSceneId()), document.getTitle(), document.getStatus(),
                document.getAuthorized() != null && document.getAuthorized() == 1, document.getEmbeddingProvider(),
                document.getChunkCount() == null ? 0 : document.getChunkCount(), document.getErrorMessage(),
                document.getVersion() == null ? 1 : document.getVersion(), Utc.text(document.getUpdatedAt()));
    }
}
