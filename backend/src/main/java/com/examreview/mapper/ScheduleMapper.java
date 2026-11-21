package com.examreview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.examreview.entity.ReviewSchedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ScheduleMapper extends BaseMapper<ReviewSchedule> {
    @Select("SELECT * FROM review_schedules WHERE id = #{id} AND user_id = #{userId} FOR UPDATE")
    ReviewSchedule selectForUpdate(@Param("id") Long id, @Param("userId") Long userId);
}
