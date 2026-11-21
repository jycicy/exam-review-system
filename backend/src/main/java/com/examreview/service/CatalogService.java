package com.examreview.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.examreview.ai.AiGateway;
import com.examreview.ai.AiModels;
import com.examreview.api.ApiViews.UserView;
import com.examreview.api.ApiViews.AiStatus;
import com.examreview.api.ApiViews.KnowledgeStat;
import com.examreview.api.ApiViews.KnowledgeView;
import com.examreview.api.ApiViews.NoticeView;
import com.examreview.api.ApiViews.Overview;
import com.examreview.api.ApiViews.PageResult;
import com.examreview.api.ApiViews.SceneView;
import com.examreview.api.ApiViews.TrendPoint;
import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import com.examreview.common.LearningClock;
import com.examreview.common.Utc;
import com.examreview.entity.KnowledgePoint;
import com.examreview.entity.LearningScene;
import com.examreview.entity.Notification;
import com.examreview.entity.Question;
import com.examreview.entity.ReviewAttempt;
import com.examreview.entity.ReviewSchedule;
import com.examreview.entity.UserAccount;
import com.examreview.mapper.AttemptMapper;
import com.examreview.mapper.KnowledgePointMapper;
import com.examreview.mapper.NotificationMapper;
import com.examreview.mapper.QuestionMapper;
import com.examreview.mapper.SceneMapper;
import com.examreview.mapper.ScheduleMapper;
import com.examreview.mapper.StatsMapper;
import com.examreview.mapper.UserMapper;
import com.examreview.security.AuthHolder;
import com.examreview.security.LoginUser;
import com.examreview.support.Support;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class CatalogService {
    private final SceneMapper sceneMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final UserMapper userMapper;
    private final NotificationMapper notificationMapper;
    private final QuestionMapper questionMapper;
    private final ScheduleMapper scheduleMapper;
    private final AttemptMapper attemptMapper;
    private final StatsMapper statsMapper;
    private final AiGateway aiGateway;

    public CatalogService(SceneMapper sceneMapper, KnowledgePointMapper knowledgePointMapper, UserMapper userMapper,
                          NotificationMapper notificationMapper, QuestionMapper questionMapper, ScheduleMapper scheduleMapper,
                          AttemptMapper attemptMapper, StatsMapper statsMapper, AiGateway aiGateway) {
        this.sceneMapper = sceneMapper;
        this.knowledgePointMapper = knowledgePointMapper;
        this.userMapper = userMapper;
        this.notificationMapper = notificationMapper;
        this.questionMapper = questionMapper;
        this.scheduleMapper = scheduleMapper;
        this.attemptMapper = attemptMapper;
        this.statsMapper = statsMapper;
        this.aiGateway = aiGateway;
    }

    public List<SceneView> scenes() {
        return sceneMapper.selectList(Wrappers.<LearningScene>lambdaQuery().eq(LearningScene::getEnabled, 1).orderByAsc(LearningScene::getSortOrder))
                .stream().map(CatalogService::sceneView).toList();
    }

    public List<KnowledgeView> knowledge(long sceneId) {
        return knowledgePointMapper.selectList(Wrappers.<KnowledgePoint>lambdaQuery()
                        .eq(KnowledgePoint::getSceneId, sceneId).eq(KnowledgePoint::getEnabled, 1).orderByAsc(KnowledgePoint::getId))
                .stream().map(CatalogService::knowledgeView).toList();
    }

    @Transactional
    public UserView meScene(long sceneId, String timezone) {
        LoginUser login = AuthHolder.require();
        UserAccount user = userMapper.selectById(login.id());
        if (sceneMapper.selectById(sceneId) == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "学习场景不存在");
        }
        user.setSceneId(sceneId);
        if (timezone != null && !timezone.isBlank() && !timezone.equals(user.getTimezone())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "时区在注册时确定，一期不能修改，避免跨学习日重复计分");
        }
        if (userMapper.updateById(user) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        return AuthService.view(user);
    }

    public AiStatus aiStatus() {
        AiModels.Status status = aiGateway.status();
        return new AiStatus(status.llmMode(), status.embeddingMode(), status.embeddingSemantic(), status.message());
    }

    public PageResult<NoticeView> notifications(long page, long size) {
        LoginUser user = AuthHolder.require();
        long current = Math.max(page, 1);
        long pageSize = size < 1 ? 10 : Math.min(size, 50);
        Page<Notification> result = notificationMapper.selectPage(new Page<>(current, pageSize), Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, user.id()).orderByDesc(Notification::getId));
        return new PageResult<>(result.getRecords().stream().map(CatalogService::notice).toList(), result.getTotal(), current, pageSize);
    }

    @Transactional
    public void read(long id) {
        LoginUser user = AuthHolder.require();
        Notification notification = notificationMapper.selectById(id);
        if (notification == null || !user.id().equals(notification.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "通知不存在");
        }
        notification.setReadFlag(1);
        notificationMapper.updateById(notification);
    }

    @Transactional
    public void readAll() {
        LoginUser user = AuthHolder.require();
        notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getUserId, user.id()).eq(Notification::getReadFlag, 0).set(Notification::getReadFlag, 1));
    }

    public Overview overview() {
        LoginUser user = AuthHolder.require();
        UserAccount account = userMapper.selectById(user.id());
        LocalDate today = LearningClock.today(account.getTimezone(), Instant.now());
        long total = countQuestions(user.id(), null);
        long pending = countQuestions(user.id(), "PENDING_CONFIRM");
        long confirmed = countQuestions(user.id(), "CONFIRMED");
        long mastered = countQuestions(user.id(), "MASTERED");
        long due = scheduleMapper.selectCount(Wrappers.<ReviewSchedule>lambdaQuery()
                .eq(ReviewSchedule::getUserId, user.id()).eq(ReviewSchedule::getStatus, "ACTIVE").le(ReviewSchedule::getDueOn, today));
        List<ReviewAttempt> objective = attemptMapper.selectList(Wrappers.<ReviewAttempt>lambdaQuery()
                .eq(ReviewAttempt::getUserId, user.id()).eq(ReviewAttempt::getMode, "OBJECTIVE"));
        long attempts = objective.size();
        long correct = objective.stream().filter(item -> item.getCorrect() != null && item.getCorrect() == 1).count();
        long reviewsToday = attemptMapper.selectCount(Wrappers.<ReviewAttempt>lambdaQuery()
                .eq(ReviewAttempt::getUserId, user.id()).eq(ReviewAttempt::getLearningDate, today));
        Double accuracy = attempts == 0 ? null : correct * 1.0 / attempts;
        return new Overview(total, pending, confirmed, mastered, due, attempts, correct, accuracy, reviewsToday);
    }

    public List<TrendPoint> trend(int days) {
        LoginUser user = AuthHolder.require();
        int window = days < 1 ? 14 : Math.min(days, 60);
        UserAccount account = userMapper.selectById(user.id());
        LocalDate today = LearningClock.today(account.getTimezone(), Instant.now());
        LocalDate from = today.minusDays(window - 1L);
        Map<LocalDate, TrendPoint> points = new java.util.LinkedHashMap<>();
        for (int i = 0; i < window; i++) {
            LocalDate date = from.plusDays(i);
            points.put(date, new TrendPoint(date.toString(), 0, 0, 0));
        }
        for (Map<String, Object> row : statsMapper.trend(user.id(), from)) {
            LocalDate date = toDate(pick(row, "learningDate"));
            if (date == null || !points.containsKey(date)) {
                continue;
            }
            points.put(date, new TrendPoint(date.toString(), number(pick(row, "reviews")), number(pick(row, "objectiveAttempts")), number(pick(row, "objectiveCorrect"))));
        }
        return new ArrayList<>(points.values());
    }

    public List<KnowledgeStat> knowledgeStats() {
        LoginUser user = AuthHolder.require();
        return statsMapper.knowledge(user.id()).stream().map(row -> new KnowledgeStat(
                String.valueOf(pick(row, "knowledgePointId")),
                String.valueOf(pick(row, "name")),
                number(pick(row, "objectiveAttempts")),
                number(pick(row, "objectiveCorrect"))
        )).toList();
    }

    private long countQuestions(long userId, String status) {
        var query = Wrappers.<Question>lambdaQuery().eq(Question::getUserId, userId);
        if (status != null) {
            query.eq(Question::getStatus, status);
        }
        return questionMapper.selectCount(query);
    }

    public static SceneView sceneView(LearningScene scene) {
        return new SceneView(Support.sid(scene.getId()), scene.getCode(), scene.getName(), scene.getDescription(),
                scene.getEnabled() != null && scene.getEnabled() == 1, scene.getSortOrder(), scene.getVersion());
    }

    public static KnowledgeView knowledgeView(KnowledgePoint point) {
        return new KnowledgeView(Support.sid(point.getId()), Support.sid(point.getSceneId()), Support.sid(point.getParentId()),
                point.getName(), point.getCode(), point.getDescription(), point.getEnabled() != null && point.getEnabled() == 1, point.getVersion());
    }

    public static NoticeView notice(Notification notification) {
        return new NoticeView(Support.sid(notification.getId()), notification.getTitle(), notification.getBody(),
                notification.getNoticeType(), notification.getReadFlag() != null && notification.getReadFlag() == 1, Utc.text(notification.getCreatedAt()));
    }

    private static Object pick(Map<String, Object> row, String key) {
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static long number(Object value) {
        return value instanceof Number number ? number.longValue() : 0;
    }

    private static LocalDate toDate(Object value) {
        if (value instanceof LocalDate date) {
            return date;
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }
        if (value == null) {
            return null;
        }
        return LocalDate.parse(value.toString().substring(0, 10));
    }

}
