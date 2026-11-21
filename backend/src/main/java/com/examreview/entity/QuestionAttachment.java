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
@TableName("question_attachments")
public class QuestionAttachment {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long questionId;
    private Long userId;
    private String originalName;
    private String storedPath;
    private String mime;
    private Long sizeBytes;
    private String sha256;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

}
