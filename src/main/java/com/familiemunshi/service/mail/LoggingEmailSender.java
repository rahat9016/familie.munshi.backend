package com.familiemunshi.service.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Default when no provider is configured: logs, never sends (no body, masked recipients). */
@Slf4j
@Component
@ConditionalOnProperty(name = "mail.provider", havingValue = "none", matchIfMissing = true)
public class LoggingEmailSender implements EmailSender {

    @Override
    public void send(EmailMessage message) {
        log.info("E-mail not sent (mail.provider=none): subject='{}' to={}", message.subject(),
                message.to().stream().map(EmailMasking::mask).toList());
    }
}
