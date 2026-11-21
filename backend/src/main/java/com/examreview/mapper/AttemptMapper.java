package com.examreview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.examreview.entity.ReviewAttempt;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AttemptMapper extends BaseMapper<ReviewAttempt> {
}
