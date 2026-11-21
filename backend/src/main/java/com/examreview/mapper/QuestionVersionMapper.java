package com.examreview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.examreview.entity.QuestionVersion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface QuestionVersionMapper extends BaseMapper<QuestionVersion> {
    @Select("SELECT * FROM question_versions WHERE question_id = #{questionId} ORDER BY version_no DESC LIMIT 1")
    QuestionVersion latest(@Param("questionId") Long questionId);
}
