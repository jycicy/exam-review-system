package com.examreview.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("question_versions")
public class QuestionVersion {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long questionId;
    private Integer versionNo;
    private Long sceneId;
    private String questionType;
    private String stem;
    private String optionsJson;
    private String standardAnswer;
    private String answerSource;
    private String userAnalysis;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
