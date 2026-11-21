package com.examreview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.examreview.entity.BankQuestion;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BankMapper extends BaseMapper<BankQuestion> {
}
