package com.examreview.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface StatsMapper {
    @Select("""
            SELECT learning_date AS learningDate, COUNT(*) AS reviews,
                   SUM(CASE WHEN mode = 'OBJECTIVE' THEN 1 ELSE 0 END) AS objectiveAttempts,
                   SUM(CASE WHEN mode = 'OBJECTIVE' AND correct = 1 THEN 1 ELSE 0 END) AS objectiveCorrect
            FROM review_attempts
            WHERE user_id = #{userId} AND learning_date >= #{from}
            GROUP BY learning_date
            ORDER BY learning_date
            """)
    List<Map<String, Object>> trend(@Param("userId") Long userId, @Param("from") LocalDate from);

    @Select("""
            SELECT kp.id AS knowledgePointId, kp.name AS name,
                   SUM(CASE WHEN a.mode = 'OBJECTIVE' THEN 1 ELSE 0 END) AS objectiveAttempts,
                   SUM(CASE WHEN a.mode = 'OBJECTIVE' AND a.correct = 1 THEN 1 ELSE 0 END) AS objectiveCorrect
            FROM review_attempts a
            JOIN question_knowledge qk ON qk.question_id = a.question_id
            JOIN knowledge_points kp ON kp.id = qk.knowledge_point_id
            WHERE a.user_id = #{userId}
            GROUP BY kp.id, kp.name
            ORDER BY kp.id
            """)
    List<Map<String, Object>> knowledge(@Param("userId") Long userId);
}
