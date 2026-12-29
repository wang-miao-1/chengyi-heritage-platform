package com.chengyi.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class UserNotificationEventListener {
    private static final Logger log = LoggerFactory.getLogger(UserNotificationEventListener.class);

    private final NotificationService notificationService;

    public UserNotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handle(UserNotificationEvent event) {
        try {
            notificationService.send(event.userId(), event.type(), event.title(), event.content(),
                    event.targetType(), event.targetId());
        } catch (RuntimeException ex) {
            log.error("站内通知写入失败，userId={}, type={}, targetType={}, targetId={}",
                    event.userId(), event.type(), event.targetType(), event.targetId(), ex);
        }
    }
}
