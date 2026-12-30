package com.familiemunshi.service.mail;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Entry point for the rest of the app. {@link #sendAsync} never blocks the
 * request and never throws: inside a transaction it waits for the commit (no
 * mail for rolled-back work), then delivers on a virtual thread with up to
 * {@value #MAX_ATTEMPTS} attempts on retryable failures.
 */
@Slf4j
@Service
public class EmailService {

    static final int MAX_ATTEMPTS = 3;

    private final EmailSender sender;
    private final Duration backoff;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public EmailService(EmailSender sender) {
        this(sender, Duration.ofSeconds(2));
    }

    EmailService(EmailSender sender, Duration backoff) {
        this.sender = sender;
        this.backoff = backoff;
    }

    public CompletableFuture<Boolean> sendAsync(EmailMessage message) {
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        Runnable submit = () -> executor.execute(() -> result.complete(deliver(message)));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    submit.run();
                }

                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) result.complete(false);
                }
            });
        } else {
            submit.run();
        }
        return result;
    }

    /** true when delivered; failures are logged without body or full addresses. */
    boolean deliver(EmailMessage message) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                sender.send(message);
                return true;
            } catch (EmailDeliveryException e) {
                boolean last = attempt == MAX_ATTEMPTS || !e.isRetryable();
                log.warn("E-mail '{}' to {} failed (attempt {}/{}): {}", message.subject(),
                        message.to().stream().map(EmailMasking::mask).toList(), attempt, MAX_ATTEMPTS, e.getMessage());
                if (last) return false;
                if (!sleep(backoff.multipliedBy(1L << (attempt - 1)))) return false;
            } catch (RuntimeException e) {
                log.error("E-mail '{}' failed unexpectedly", message.subject(), e);
                return false;
            }
        }
        return false;
    }

    private static boolean sleep(Duration d) {
        try {
            Thread.sleep(d);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @PreDestroy
    void shutdown() {
        executor.close();
    }
}
