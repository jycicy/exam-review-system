package com.examreview.service;

import com.examreview.entity.AuditLog;
import com.examreview.mapper.AuditMapper;
import com.examreview.support.Support;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
    private final AuditMapper auditMapper;

    public AuditService(AuditMapper auditMapper) {
        this.auditMapper = auditMapper;
    }

    public void record(Long actorId, String action, String targetType, Long targetId, String detail) {
        AuditLog log = new AuditLog();
        log.setActorId(actorId);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        String text = detail == null ? "" : detail.replaceAll("(?i)(password|token|secret|authorization)\\s*[:=]\\s*\\S+", "$1=[masked]");
        log.setDetailText(Support.clip(text, 500));
        log.setIp(Support.clientIp());
        auditMapper.insert(log);
    }
}
