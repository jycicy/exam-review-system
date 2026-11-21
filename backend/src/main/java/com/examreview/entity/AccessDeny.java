package com.examreview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("access_denylist")
public class AccessDeny {
    @TableId(type = IdType.INPUT)
    private String jti;
    private LocalDateTime expiresAt;
}
