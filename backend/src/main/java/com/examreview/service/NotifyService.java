package com.examreview.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.examreview.entity.Notification;
import com.examreview.mapper.NotificationMapper;
import com.examreview.support.Support;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class NotifyService {
    private final NotificationMapper notificationMapper;

    public NotifyService(NotificationMapper notificationMapper) {
        this.notificationMapper = notificationMapper;
    }

    public void once(Long userId, String title, String body, String type, String dedupeKey, String relatedType, Long relatedId) {
        if (dedupeKey != null) {
            Long count = notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery().eq(Notification::getDedupeKey, dedupeKey));
            if (count != null && count > 0) {
                return;
            }
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(Support.clip(title, 120));
        notification.setBody(Support.clip(body, 1000));
        notification.setNoticeType(type);
        notification.setReadFlag(0);
        notification.setDedupeKey(dedupeKey);
        notification.setRelatedType(relatedType);
        notification.setRelatedId(relatedId);
        try {
            notificationMapper.insert(notification);
        } catch (DuplicateKeyException ignored) {
            // 并发去重
        }
    }
}
