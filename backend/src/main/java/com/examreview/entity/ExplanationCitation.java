package com.examreview.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("explanation_citations")
public class ExplanationCitation {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long explanationId;
    private Long documentId;
    private Long chunkId;
    private String chromaId;
    private String quoteText;
    private BigDecimal score;

}
