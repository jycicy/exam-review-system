package com.examreview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.examreview.entity.PracticeSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

@Mapper
public interface SessionMapper extends BaseMapper<PracticeSession> {
    @Select("SELECT * FROM practice_sessions WHERE id = #{id} AND user_id = #{userId} FOR UPDATE")
    PracticeSession selectForUpdateById(@Param("id") Long id, @Param("userId") Long userId);

    @Select("SELECT * FROM practice_sessions WHERE user_id = #{userId} AND study_date = #{studyDate} FOR UPDATE")
    PracticeSession selectForUpdateByDate(@Param("userId") Long userId, @Param("studyDate") LocalDate studyDate);
}
