package com.familiemunshi.common.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Deletes stored files once the surrounding transaction commits, so a
 * rolled-back delete never loses a file that is still referenced.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StorageCleanup {

    private final FileStorageService fileStorageService;

    public void deleteAfterCommit(Collection<String> keys) {
        List<String> toDelete = keys.stream().filter(Objects::nonNull).filter(k -> !k.isBlank()).toList();
        if (toDelete.isEmpty()) return;
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            toDelete.forEach(this::deleteQuietly);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                toDelete.forEach(StorageCleanup.this::deleteQuietly);
            }
        });
    }

    public void deleteAfterCommit(String key) {
        deleteAfterCommit(key == null ? List.of() : List.of(key));
    }

    /** A file uploaded inside a transaction is removed again if that transaction rolls back. */
    public void deleteOnRollback(String key) {
        if (key == null || key.isBlank() || !TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) deleteQuietly(key);
            }
        });
    }

    private void deleteQuietly(String key) {
        try {
            fileStorageService.deleteFile(key);
        } catch (Exception e) {
            log.error("Failed to delete stored file: {}", key, e);
        }
    }
}
