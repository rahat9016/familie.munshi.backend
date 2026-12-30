package com.familiemunshi.service.mail;

import java.util.List;

/**
 * One outgoing mail. {@code html} is the body; {@code replyTo} is optional.
 */
public record EmailMessage(List<String> to, String subject, String html, String replyTo) {

    public EmailMessage {
        if (to == null || to.isEmpty()) throw new IllegalArgumentException("E-mail needs at least one recipient");
        if (to.stream().anyMatch(a -> a == null || a.isBlank() || !a.contains("@")))
            throw new IllegalArgumentException("Invalid recipient address");
        if (subject == null || subject.isBlank()) throw new IllegalArgumentException("E-mail needs a subject");
        to = List.copyOf(to);
        html = html == null ? "" : html;
    }

    public static EmailMessage of(String to, String subject, String html) {
        return new EmailMessage(List.of(to), subject, html, null);
    }
}
