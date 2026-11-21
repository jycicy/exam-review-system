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
@TableName("questions")
public class Question {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;
    private Long sceneId;
    private String source;
    private String questionType;
    private String stem;
    private String optionsJson;
    private String standardAnswer;
    private String answerSource;
    private String answerEvidence;
    private String userAnalysis;
    private String status;
    private String parseNote;
    private Integer demoMark;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @Version
    private Integer version;

}
