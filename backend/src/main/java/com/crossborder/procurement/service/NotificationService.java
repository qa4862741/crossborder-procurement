package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.AppUser;
import com.crossborder.procurement.domain.Notification;
import com.crossborder.procurement.domain.enums.AccountStatus;
import com.crossborder.procurement.domain.enums.NotificationStatus;
import com.crossborder.procurement.domain.enums.NotificationType;
import com.crossborder.procurement.domain.enums.UserRole;
import com.crossborder.procurement.repo.AppUserRepository;
import com.crossborder.procurement.repo.NotificationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;

/**
 * In-app notifications are persisted in their own transaction so that a
 * notification failure never rolls back a confirmed business action.
 */
@Slf4j
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AppUserRepository userRepository;
    private final TransactionTemplate transactionTemplate;

    public NotificationService(NotificationRepository notificationRepository,
                               AppUserRepository userRepository,
                               PlatformTransactionManager transactionManager) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void notifyUser(Long userId, NotificationType type, String title, String body,
                           String bizType, Long bizId, String actionPath) {
        if (userId == null) {
            return;
        }
        try {
            transactionTemplate.executeWithoutResult(status -> {
                Notification notification = new Notification();
                notification.setRecipientUserId(userId);
                notification.setType(type);
                notification.setTitle(title);
                notification.setBody(body);
                notification.setBizType(bizType);
                notification.setBizId(bizId);
                notification.setActionPath(actionPath);
                notification.setStatus(NotificationStatus.SENT);
                notification.setSentAt(Instant.now());
                notificationRepository.save(notification);
            });
        } catch (Exception ex) {
            log.error("Notification delivery failed for user={} type={} biz={}#{}", userId, type, bizType, bizId, ex);
        }
    }

    public void notifyCustomer(Long customerId, NotificationType type, String title, String body,
                               String bizType, Long bizId, String actionPath) {
        try {
            List<AppUser> users = userRepository.findByCustomerIdOrderByIdAsc(customerId);
            for (AppUser user : users) {
                if (user.getStatus() == AccountStatus.ACTIVE && user.getRole() == UserRole.CUSTOMER) {
                    notifyUser(user.getId(), type, title, body, bizType, bizId, actionPath);
                }
            }
        } catch (Exception ex) {
            log.error("Notification delivery failed for customer={} type={}", customerId, type, ex);
        }
    }

    public void notifyOperators(NotificationType type, String title, String body,
                                String bizType, Long bizId, String actionPath) {
        try {
            List<AppUser> staff = userRepository.findByRoleInAndStatus(
                    List.of(UserRole.OPERATOR, UserRole.ADMIN), AccountStatus.ACTIVE);
            for (AppUser user : staff) {
                notifyUser(user.getId(), type, title, body, bizType, bizId, actionPath);
            }
        } catch (Exception ex) {
            log.error("Notification delivery failed for operators type={}", type, ex);
        }
    }

    @Transactional(readOnly = true)
    public Page<Notification> list(Long userId, boolean unreadOnly, Pageable pageable) {
        return unreadOnly
                ? notificationRepository.findByRecipientUserIdAndReadAtIsNullOrderByIdDesc(userId, pageable)
                : notificationRepository.findByRecipientUserIdOrderByIdDesc(userId, pageable);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByRecipientUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public Notification markRead(Long userId, Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> com.crossborder.procurement.common.ApiException.notFound("通知不存在"));
        if (!notification.getRecipientUserId().equals(userId)) {
            throw com.crossborder.procurement.common.ApiException.notFound("通知不存在");
        }
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notificationRepository.save(notification);
        }
        return notification;
    }

    @Transactional
    public int markAllRead(Long userId) {
        Page<Notification> unread = notificationRepository
                .findByRecipientUserIdAndReadAtIsNullOrderByIdDesc(userId,
                        org.springframework.data.domain.PageRequest.of(0, 500));
        for (Notification notification : unread.getContent()) {
            notification.setReadAt(Instant.now());
            notificationRepository.save(notification);
        }
        return unread.getNumberOfElements();
    }

    public void retryFailed() {
        List<Notification> failed = notificationRepository.findByStatusOrderByIdAsc(NotificationStatus.FAILED);
        for (Notification notification : failed) {
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(Instant.now());
            notification.setRetryCount(notification.getRetryCount() + 1);
            notificationRepository.save(notification);
        }
    }
}
