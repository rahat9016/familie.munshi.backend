package com.familiemunshi.service.mail;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailServiceTest {

    private static final EmailMessage MAIL = EmailMessage.of("a@example.com", "Hi", "x");

    /** Throws the queued failures in order, then succeeds. */
    private static final class ScriptedSender implements EmailSender {
        final Deque<RuntimeException> failures = new ArrayDeque<>();
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public void send(EmailMessage message) {
            calls.incrementAndGet();
            RuntimeException next = failures.poll();
            if (next != null) throw next;
        }
    }

    @Test
    void retriesRetryableFailuresThenDelivers() throws Exception {
        ScriptedSender s = new ScriptedSender();
        s.failures.add(new EmailDeliveryException("429", true));
        s.failures.add(new EmailDeliveryException("503", true));
        EmailService service = new EmailService(s, Duration.ofMillis(1));

        assertThat(service.sendAsync(MAIL).get(5, TimeUnit.SECONDS)).isTrue();
        assertThat(s.calls.get()).isEqualTo(3);
    }

    @Test
    void givesUpAfterMaxAttempts() {
        ScriptedSender s = new ScriptedSender();
        for (int i = 0; i < 5; i++) s.failures.add(new EmailDeliveryException("503", true));
        assertThat(new EmailService(s, Duration.ofMillis(1)).deliver(MAIL)).isFalse();
        assertThat(s.calls.get()).isEqualTo(EmailService.MAX_ATTEMPTS);
    }

    @Test
    void doesNotRetryPermanentFailures() {
        ScriptedSender s = new ScriptedSender();
        s.failures.add(new EmailDeliveryException("403", false));
        assertThat(new EmailService(s, Duration.ofMillis(1)).deliver(MAIL)).isFalse();
        assertThat(s.calls.get()).isEqualTo(1);
    }

    @Test
    void validatesMessage() {
        assertThatThrownBy(() -> EmailMessage.of("not-an-address", "Hi", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EmailMessage.of("a@example.com", " ", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThat(EmailMasking.mask("jane.doe@example.com")).isEqualTo("j***@example.com");
    }
}
