package com.examreview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.examreview.entity.Question;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface QuestionMapper extends BaseMapper<Question> {
    @Select("SELECT * FROM questions WHERE id = #{id} AND user_id = #{userId} FOR UPDATE")
    Question selectForUpdate(@Param("id") Long id, @Param("userId") Long userId);
}
