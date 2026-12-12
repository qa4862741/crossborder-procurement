package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.Notification;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.NotificationService;
import com.crossborder.procurement.service.OpsAssembler;
import com.crossborder.procurement.web.dto.OpsDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final OpsAssembler opsAssembler;
    private final CurrentUser currentUser;

    @GetMapping
    public PageResponse<OpsDtos.NotificationView> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AuthUser user = currentUser.require();
        int safeSize = size <= 0 ? 20 : Math.min(size, 100);
        var result = notificationService.list(user.id(), unreadOnly,
                PageRequest.of(Math.max(page, 0), safeSize));
        return PageResponse.of(result.map(opsAssembler::notificationView));
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() {
        AuthUser user = currentUser.require();
        return Map.of("count", notificationService.unreadCount(user.id()));
    }

    @PostMapping("/{id}/read")
    public OpsDtos.NotificationView markRead(@PathVariable Long id) {
        AuthUser user = currentUser.require();
        Notification notification = notificationService.markRead(user.id(), id);
        return opsAssembler.notificationView(notification);
    }

    @PostMapping("/read-all")
    public Map<String, Integer> markAllRead() {
        AuthUser user = currentUser.require();
        return Map.of("updated", notificationService.markAllRead(user.id()));
    }
}
