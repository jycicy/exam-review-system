package com.examreview.service;

import com.examreview.entity.Question;
import com.examreview.entity.QuestionVersion;
import com.examreview.mapper.QuestionVersionMapper;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class QuestionVersionService {
    private final QuestionVersionMapper versionMapper;

    public QuestionVersionService(QuestionVersionMapper versionMapper) {
        this.versionMapper = versionMapper;
    }

    public long capture(Question question) {
        QuestionVersion latest = versionMapper.latest(question.getId());
        if (latest != null && same(latest, question)) {
            return latest.getId();
        }
        QuestionVersion row = new QuestionVersion();
        row.setQuestionId(question.getId());
        row.setVersionNo(latest == null || latest.getVersionNo() == null ? 1 : latest.getVersionNo() + 1);
        row.setSceneId(question.getSceneId());
        row.setQuestionType(question.getQuestionType());
        row.setStem(question.getStem());
        row.setOptionsJson(question.getOptionsJson());
        row.setStandardAnswer(question.getStandardAnswer());
        row.setAnswerSource(question.getAnswerSource());
        row.setUserAnalysis(question.getUserAnalysis());
        versionMapper.insert(row);
        return row.getId();
    }

    public QuestionVersion find(long id) {
        return versionMapper.selectById(id);
    }

    private static boolean same(QuestionVersion version, Question question) {
        return Objects.equals(version.getStem(), question.getStem())
                && Objects.equals(version.getOptionsJson(), question.getOptionsJson())
                && Objects.equals(version.getStandardAnswer(), question.getStandardAnswer())
                && Objects.equals(version.getQuestionType(), question.getQuestionType())
                && Objects.equals(version.getSceneId(), question.getSceneId());
    }
}
