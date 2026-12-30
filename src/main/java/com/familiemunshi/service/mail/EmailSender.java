package com.familiemunshi.service.mail;

/** Delivers one mail synchronously; throws {@link EmailDeliveryException} on failure. */
public interface EmailSender {
    void send(EmailMessage message);
}
