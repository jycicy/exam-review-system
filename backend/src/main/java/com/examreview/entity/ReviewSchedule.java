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
@TableName("review_schedules")
public class ReviewSchedule {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;
    private Long questionId;
    private BigDecimal easeFactor;
    private Integer easeMilli;
    private Integer repetitions;
    private Integer intervalDays;
    private LocalDate dueOn;
    private LocalDateTime dueAt;
    private Integer cycleCount;
    private Integer lapses;
    private Integer consecutiveCorrect;
    private String status;
    private Integer lastQuality;
    private LocalDateTime lastReviewedAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @Version
    private Integer version;

}
