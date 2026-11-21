package com.examreview.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface LinkMapper {
    @Delete("DELETE FROM question_knowledge WHERE question_id = #{questionId}")
    int deleteQuestionLinks(@Param("questionId") Long questionId);

    @Insert("INSERT INTO question_knowledge(question_id, knowledge_point_id) VALUES(#{questionId}, #{knowledgePointId})")
    int insertQuestionLink(@Param("questionId") Long questionId, @Param("knowledgePointId") Long knowledgePointId);

    @Select("SELECT knowledge_point_id FROM question_knowledge WHERE question_id = #{questionId}")
    List<Long> questionKnowledgeIds(@Param("questionId") Long questionId);

    @Delete("DELETE FROM bank_question_knowledge WHERE bank_question_id = #{bankId}")
    int deleteBankLinks(@Param("bankId") Long bankId);

    @Insert("INSERT INTO bank_question_knowledge(bank_question_id, knowledge_point_id) VALUES(#{bankId}, #{knowledgePointId})")
    int insertBankLink(@Param("bankId") Long bankId, @Param("knowledgePointId") Long knowledgePointId);

    @Select("SELECT knowledge_point_id FROM bank_question_knowledge WHERE bank_question_id = #{bankId}")
    List<Long> bankKnowledgeIds(@Param("bankId") Long bankId);
}
