package com.crossborder.procurement.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class GroupDeadlineScheduler {

    private final GroupBuyService groupBuyService;

    @Scheduled(fixedDelay = 15000, initialDelay = 10000)
    public void closeDueGroups() {
        try {
            int closed = groupBuyService.closeDueGroups();
            if (closed > 0) {
                log.info("Closed {} group buys at deadline", closed);
            }
        } catch (Exception ex) {
            log.error("Failed to close due group buys", ex);
        }
    }
}
