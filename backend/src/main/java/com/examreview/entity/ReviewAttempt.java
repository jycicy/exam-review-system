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
@TableName("review_attempts")
public class ReviewAttempt {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;
    private Long scheduleId;
    private Long questionId;
    private String idempotencyKey;
    private String mode;
    private String submittedAnswer;
    private String selfRating;
    private Integer quality;
    private Integer correct;
    private LocalDate learningDate;
    private BigDecimal easeBefore;
    private Integer intervalBefore;
    private Integer repsBefore;
    private BigDecimal easeAfter;
    private Integer intervalAfter;
    private Integer repsAfter;
    private LocalDate dueOnAfter;
    private LocalDateTime dueAtAfter;
    private String bodyHash;
    private Integer hintUsed;
    private Long questionVersionId;
    private Long sessionId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

}
