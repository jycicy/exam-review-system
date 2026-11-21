package com.examreview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.examreview.entity.ExplanationCitation;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CitationMapper extends BaseMapper<ExplanationCitation> {
}
