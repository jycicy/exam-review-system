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
@TableName("kb_documents")
public class KbDocument {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long sceneId;
    private String title;
    private String originalName;
    private String storedPath;
    private String contentSha256;
    private String status;
    private Integer authorized;
    private String embeddingProvider;
    private Integer chunkCount;
    private String errorMessage;
    private Long createdBy;
    private LocalDateTime deletedAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
    @Version
    private Integer version;

}
