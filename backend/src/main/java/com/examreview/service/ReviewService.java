package com.examreview.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.examreview.api.ApiViews.AttemptView;
import com.examreview.api.ApiViews.ScheduleView;
import com.examreview.api.ApiViews.TodayItem;
import com.examreview.common.AppClock;
import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import com.examreview.common.LearningClock;
import com.examreview.entity.PracticeSession;
import com.examreview.entity.Question;
import com.examreview.entity.ReviewAttempt;
import com.examreview.entity.ReviewSchedule;
import com.examreview.entity.UserAccount;
import com.examreview.mapper.AttemptMapper;
import com.examreview.mapper.QuestionMapper;
import com.examreview.mapper.ScheduleMapper;
import com.examreview.mapper.SessionMapper;
import com.examreview.mapper.UserMapper;
import com.examreview.reviewalg.AnswerGrader;
import com.examreview.reviewalg.ReviewAlgorithm;
import com.examreview.security.AuthHolder;
import com.examreview.security.LoginUser;
import com.examreview.support.Support;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class ReviewService {
    private final ScheduleMapper scheduleMapper;
    private final AttemptMapper attemptMapper;
    private final QuestionMapper questionMapper;
    private final UserMapper userMapper;
    private final SessionMapper sessionMapper;
    private final Support support;
    private final AuditService auditService;
    private final NotifyService notifyService;
    private final QuestionVersionService questionVersionService;
    private final TransactionTemplate transactionTemplate;
    private final AppClock clock;

    public ReviewService(ScheduleMapper scheduleMapper, AttemptMapper attemptMapper, QuestionMapper questionMapper,
                         UserMapper userMapper, SessionMapper sessionMapper, Support support, AuditService auditService,
                         NotifyService notifyService, QuestionVersionService questionVersionService,
                         TransactionTemplate transactionTemplate, AppClock clock) {
        this.scheduleMapper = scheduleMapper;
        this.attemptMapper = attemptMapper;
        this.questionMapper = questionMapper;
        this.userMapper = userMapper;
        this.sessionMapper = sessionMapper;
        this.support = support;
        this.auditService = auditService;
        this.notifyService = notifyService;
        this.questionVersionService = questionVersionService;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    public List<ScheduleView> generate(List<Long> questionIds) {
        LoginUser user = AuthHolder.require();
        UserAccount account = userMapper.selectById(user.id());
        Instant now = clock.instant();
        ZoneId zone = LearningClock.zone(account.getTimezone());
        LocalDate today = ReviewAlgorithm.studyDate(now, zone);
        List<Question> questions = loadConfirmed(user.id(), questionIds);
        List<ScheduleView> views = new ArrayList<>();
        for (Question question : questions) {
            ReviewSchedule existing = scheduleMapper.selectOne(Wrappers.<ReviewSchedule>lambdaQuery()
                    .eq(ReviewSchedule::getUserId, user.id()).eq(ReviewSchedule::getQuestionId, question.getId()));
            if (existing != null) {
                views.add(QuestionService.scheduleView(existing));
                continue;
            }
            ReviewSchedule schedule = new ReviewSchedule();
            schedule.setUserId(user.id());
            schedule.setQuestionId(question.getId());
            schedule.setEaseMilli(ReviewAlgorithm.INITIAL_E);
            schedule.setEaseFactor(new BigDecimal("2.500"));
            schedule.setRepetitions(0);
            schedule.setIntervalDays(0);
            schedule.setConsecutiveCorrect(0);
            schedule.setLapses(0);
            schedule.setCycleCount(0);
            schedule.setDueAt(utc(now));
            schedule.setDueOn(today);
            schedule.setStatus("ACTIVE");
            scheduleMapper.insert(schedule);
            views.add(QuestionService.scheduleView(schedule));
        }
        auditService.record(user.id(), "PLAN_GENERATE", "USER", user.id(), "count=" + views.size());
        return views;
    }

    public List<TodayItem> today() {
        LoginUser user = AuthHolder.require();
        UserAccount account = userMapper.selectById(user.id());
        Instant now = clock.instant();
        ZoneId zone = LearningClock.zone(account.getTimezone());
        PracticeSession session = openSession(account, now);
        List<ReviewSchedule> schedules = scheduleMapper.selectList(Wrappers.<ReviewSchedule>lambdaQuery()
                .eq(ReviewSchedule::getUserId, user.id())
                .eq(ReviewSchedule::getStatus, "ACTIVE")
                .orderByAsc(ReviewSchedule::getDueAt)
                .orderByAsc(ReviewSchedule::getId));
        List<TodayItem> items = new ArrayList<>();
        for (ReviewSchedule schedule : schedules) {
            if (!ReviewAlgorithm.isDue(instant(schedule.getDueAt()), now, zone)) {
                continue;
            }
            Question question = questionMapper.selectById(schedule.getQuestionId());
            if (question == null || !user.id().equals(question.getUserId()) || !"CONFIRMED".equals(question.getStatus())) {
                continue;
            }
            items.add(new TodayItem(Support.sid(schedule.getId()), Support.sid(question.getId()), question.getQuestionType(),
                    question.getStem(), support.readOptions(question.getOptionsJson()),
                    question.getStandardAnswer() != null && !question.getStandardAnswer().isBlank(),
                    schedule.getDueOn() == null ? null : schedule.getDueOn().toString(), schedule.getVersion(),
                    schedule.getIntervalDays() == null ? 0 : schedule.getIntervalDays(), easeOf(schedule), Support.sid(session.getId())));
        }
        if (!items.isEmpty()) {
            notifyService.once(user.id(), "今天有错题要复习", "有 " + items.size() + " 道题到期。打开今日复习即可重做。",
                    "DUE", "due:" + user.id() + ":" + session.getStudyDate(), "USER", user.id());
        }
        return items;
    }

    public List<ScheduleView> plan(LocalDate from, LocalDate to) {
        LoginUser user = AuthHolder.require();
        return scheduleMapper.selectList(Wrappers.<ReviewSchedule>lambdaQuery()
                        .eq(ReviewSchedule::getUserId, user.id())
                        .ge(from != null, ReviewSchedule::getDueOn, from)
                        .le(to != null, ReviewSchedule::getDueOn, to)
                        .orderByAsc(ReviewSchedule::getDueOn))
                .stream().map(QuestionService::scheduleView).toList();
    }

    public AttemptView submit(Long sessionId, long scheduleId, int version, String idempotencyKey, String mode,
                              String answer, String selfRating, boolean hintUsed) {
        LoginUser user = AuthHolder.require();
        if (idempotencyKey == null || !idempotencyKey.matches("[A-Za-z0-9_-]{8,80}")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "幂等键需要 8 到 80 位字母、数字、下划线或连字符");
        }
        try {
            return transactionTemplate.execute(status -> doSubmit(user, sessionId, scheduleId, version, idempotencyKey, mode, answer, selfRating, hintUsed));
        } catch (DataIntegrityViolationException ex) {
            ReviewAttempt existing = find(user.id(), idempotencyKey);
            if (existing != null && sameBody(existing, bodyHash(mode, answer, selfRating, hintUsed, scheduleId))) {
                return toView(existing, true);
            }
            throw new BizException(ErrorCode.IDEMPOTENCY);
        }
    }

    private AttemptView doSubmit(LoginUser user, Long sessionId, long scheduleId, int version, String idempotencyKey,
                                 String mode, String answer, String selfRating, boolean hintUsed) {
        ReviewSchedule peek = scheduleMapper.selectById(scheduleId);
        if (peek == null || !user.id().equals(peek.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "复习计划不存在");
        }
        Question question = questionMapper.selectForUpdate(peek.getQuestionId(), user.id());
        if (question == null || !"CONFIRMED".equals(question.getStatus()) && !"MASTERED".equals(question.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "题目还不能复习");
        }
        ReviewSchedule schedule = scheduleMapper.selectForUpdate(scheduleId, user.id());
        if (schedule == null || !"ACTIVE".equals(schedule.getStatus())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该题已归档，请先恢复");
        }
        UserAccount account = userMapper.selectById(user.id());
        Instant now = clock.instant();
        PracticeSession session = lockSession(account, sessionId, now);
        String hash = bodyHash(mode, answer, selfRating, hintUsed, scheduleId);
        ReviewAttempt existing = find(user.id(), idempotencyKey);
        if (existing != null) {
            if (!sameBody(existing, hash)) {
                throw new BizException(ErrorCode.IDEMPOTENCY);
            }
            return toView(existing, true);
        }
        if (!Objects.equals(schedule.getVersion(), version)) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        if (!now.isBefore(instant(session.getExpiresAt()))) {
            throw new BizException(ErrorCode.SESSION_EXPIRED);
        }
        Long sameDay = attemptMapper.selectCount(Wrappers.<ReviewAttempt>lambdaQuery()
                .eq(ReviewAttempt::getUserId, user.id())
                .eq(ReviewAttempt::getQuestionId, question.getId())
                .eq(ReviewAttempt::getLearningDate, session.getStudyDate()));
        if (sameDay != null && sameDay > 0) {
            throw new BizException(ErrorCode.IDEMPOTENCY, "这道题在当前学习日已经记过分");
        }
        long versionId = questionVersionService.capture(question);
        ZoneId zone = LearningClock.zone(session.getTimezone());
        Integer correct = null;
        String submitted = null;
        int quality;
        if ("OBJECTIVE".equals(mode) || "AUTO".equals(mode)) {
            boolean matched = AnswerGrader.same(question.getQuestionType(), question.getStandardAnswer(), answer);
            correct = matched ? 1 : 0;
            submitted = AnswerGrader.normalize(question.getQuestionType(), answer);
            quality = ReviewAlgorithm.resolveQuality("OBJECTIVE", matched, selfRating, hintUsed);
        } else {
            quality = ReviewAlgorithm.resolveQuality("SELF", null, selfRating, hintUsed);
        }
        ReviewAlgorithm.State before = new ReviewAlgorithm.State(easeMilli(schedule), successes(schedule),
                schedule.getIntervalDays() == null ? 0 : schedule.getIntervalDays(), schedule.getLapses() == null ? 0 : schedule.getLapses());
        ReviewAlgorithm.Outcome outcome = ReviewAlgorithm.step(before, quality);
        Instant due = outcome.archive() ? null : ReviewAlgorithm.dueInstant(now, zone, outcome.state().intervalDays());
        ReviewAttempt attempt = new ReviewAttempt();
        attempt.setUserId(user.id());
        attempt.setScheduleId(schedule.getId());
        attempt.setQuestionId(question.getId());
        attempt.setIdempotencyKey(idempotencyKey);
        attempt.setBodyHash(hash);
        attempt.setMode("SELF".equals(mode) ? "SELF" : "OBJECTIVE");
        attempt.setSubmittedAnswer(submitted);
        attempt.setSelfRating(selfRating);
        attempt.setHintUsed(hintUsed ? 1 : 0);
        attempt.setQuality(quality);
        attempt.setCorrect(correct);
        attempt.setLearningDate(session.getStudyDate());
        attempt.setQuestionVersionId(versionId);
        attempt.setSessionId(session.getId());
        attempt.setEaseBefore(BigDecimal.valueOf(before.easeMilli(), 3));
        attempt.setIntervalBefore(before.intervalDays());
        attempt.setRepsBefore(before.successes());
        attempt.setEaseAfter(BigDecimal.valueOf(outcome.state().easeMilli(), 3));
        attempt.setIntervalAfter(outcome.state().intervalDays());
        attempt.setRepsAfter(outcome.state().successes());
        attempt.setDueOnAfter(due == null ? session.getStudyDate() : ReviewAlgorithm.studyDate(due, zone));
        attempt.setDueAtAfter(due == null ? null : utc(due));
        attemptMapper.insert(attempt);
        schedule.setEaseMilli(outcome.state().easeMilli());
        schedule.setEaseFactor(BigDecimal.valueOf(outcome.state().easeMilli(), 3));
        schedule.setRepetitions(outcome.state().successes());
        schedule.setConsecutiveCorrect(outcome.state().successes());
        schedule.setIntervalDays(outcome.state().intervalDays());
        schedule.setLapses(outcome.state().lapses());
        schedule.setLastQuality(quality);
        schedule.setLastReviewedAt(utc(now));
        if (outcome.archive()) {
            schedule.setStatus("MASTERED");
            schedule.setDueAt(null);
            schedule.setDueOn(null);
            question.setStatus("MASTERED");
            questionMapper.updateById(question);
        } else {
            schedule.setDueAt(utc(due));
            schedule.setDueOn(ReviewAlgorithm.studyDate(due, zone));
        }
        if (scheduleMapper.updateById(schedule) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        auditService.record(user.id(), "REVIEW_SUBMIT", "QUESTION", question.getId(), "q=" + quality + ",archive=" + outcome.archive());
        return toView(attempt, false);
    }

    private PracticeSession openSession(UserAccount account, Instant now) {
        ZoneId zone = LearningClock.zone(account.getTimezone());
        LocalDate studyDate = ReviewAlgorithm.studyDate(now, zone);
        PracticeSession existing = sessionMapper.selectOne(Wrappers.<PracticeSession>lambdaQuery()
                .eq(PracticeSession::getUserId, account.getId()).eq(PracticeSession::getStudyDate, studyDate));
        if (existing != null) {
            return existing;
        }
        PracticeSession session = newSession(account, studyDate, zone, now);
        try {
            sessionMapper.insert(session);
            return session;
        } catch (DuplicateKeyException ex) {
            return sessionMapper.selectOne(Wrappers.<PracticeSession>lambdaQuery()
                    .eq(PracticeSession::getUserId, account.getId()).eq(PracticeSession::getStudyDate, studyDate));
        }
    }

    private PracticeSession lockSession(UserAccount account, Long sessionId, Instant now) {
        if (sessionId != null) {
            PracticeSession session = sessionMapper.selectForUpdateById(sessionId, account.getId());
            if (session == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "学习会话不存在");
            }
            return session;
        }
        ZoneId zone = LearningClock.zone(account.getTimezone());
        LocalDate studyDate = ReviewAlgorithm.studyDate(now, zone);
        PracticeSession session = sessionMapper.selectForUpdateByDate(account.getId(), studyDate);
        if (session != null) {
            return session;
        }
        session = newSession(account, studyDate, zone, now);
        try {
            sessionMapper.insert(session);
        } catch (DuplicateKeyException ex) {
            session = sessionMapper.selectForUpdateByDate(account.getId(), studyDate);
        }
        return session;
    }

    private static PracticeSession newSession(UserAccount account, LocalDate studyDate, ZoneId zone, Instant now) {
        PracticeSession session = new PracticeSession();
        session.setUserId(account.getId());
        session.setStudyDate(studyDate);
        session.setTimezone(zone.getId());
        session.setExpiresAt(utc(ReviewAlgorithm.nextLocalMidnight(now, zone)));
        return session;
    }

    private static String bodyHash(String mode, String answer, String selfRating, boolean hintUsed, long scheduleId) {
        String canonical = (mode == null ? "" : mode.trim().toUpperCase()) + "|" + (answer == null ? "" : answer.trim().toUpperCase())
                + "|" + (selfRating == null ? "" : selfRating.trim().toUpperCase()) + "|" + hintUsed + "|" + scheduleId;
        return Support.sha256(canonical);
    }

    private static boolean sameBody(ReviewAttempt attempt, String hash) {
        return attempt.getBodyHash() == null || attempt.getBodyHash().isBlank() || attempt.getBodyHash().equals(hash);
    }

    private ReviewAttempt find(long userId, String key) {
        return attemptMapper.selectOne(Wrappers.<ReviewAttempt>lambdaQuery()
                .eq(ReviewAttempt::getUserId, userId).eq(ReviewAttempt::getIdempotencyKey, key));
    }

    private AttemptView toView(ReviewAttempt attempt, boolean replay) {
        ReviewSchedule schedule = scheduleMapper.selectById(attempt.getScheduleId());
        Question question = questionMapper.selectById(attempt.getQuestionId());
        int version = schedule == null || schedule.getVersion() == null ? 1 : schedule.getVersion();
        boolean archived = schedule != null && "MASTERED".equals(schedule.getStatus());
        String due = attempt.getDueAtAfter() == null ? null : attempt.getDueOnAfter().toString();
        return new AttemptView(Support.sid(attempt.getId()), replay, attempt.getMode(), attempt.getCorrect(), attempt.getQuality(),
                due, attempt.getIntervalAfter(), attempt.getEaseAfter(), attempt.getRepsAfter(), archived, version,
                question == null ? null : question.getStandardAnswer());
    }

    private List<Question> loadConfirmed(long userId, List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                    .eq(Question::getUserId, userId).eq(Question::getStatus, "CONFIRMED"));
        }
        List<Question> questions = questionMapper.selectList(Wrappers.<Question>lambdaQuery()
                .eq(Question::getUserId, userId).in(Question::getId, questionIds));
        if (questions.size() != questionIds.stream().distinct().count()) {
            throw new BizException(ErrorCode.NOT_FOUND, "题目不存在");
        }
        if (questions.stream().anyMatch(question -> !"CONFIRMED".equals(question.getStatus()))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只有已确认的题目可以加入计划");
        }
        return questions;
    }

    private static int easeMilli(ReviewSchedule schedule) {
        return schedule.getEaseMilli() == null ? ReviewAlgorithm.INITIAL_E : schedule.getEaseMilli();
    }

    private static int successes(ReviewSchedule schedule) {
        return schedule.getConsecutiveCorrect() == null ? 0 : schedule.getConsecutiveCorrect();
    }

    private static BigDecimal easeOf(ReviewSchedule schedule) {
        return BigDecimal.valueOf(easeMilli(schedule), 3);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC);
    }
}
