package com.sathwik.vaultdrop.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ExpiryCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(ExpiryCleanupScheduler.class);
    private final VaultService vaultService;

    public ExpiryCleanupScheduler(VaultService vaultService) {
        this.vaultService = vaultService;
    }

    @Scheduled(fixedRate = 60000)
    public void purgeExpired() {
        int removed = vaultService.cleanupExpiredItems();
        if (removed > 0) {
            log.info("Purged {} expired VaultDrop item(s)", removed);
        }
    }
}
