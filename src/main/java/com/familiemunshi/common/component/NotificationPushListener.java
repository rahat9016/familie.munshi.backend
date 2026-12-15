package com.familiemunshi.common.component;

import com.familiemunshi.http.dtos.responses.NotificationResponse;
import com.familiemunshi.service.entities.NotificationPush;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.NOTIFICATION_QUEUE;

/** Delivers committed notifications to every open socket of each recipient. */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationPushListener {

    private final SimpMessagingTemplate messagingTemplate;

    @TransactionalEventListener
    public void push(NotificationPush push) {
        NotificationResponse payload = NotificationResponse.from(push.notification());

        for (UUID recipientId : push.recipientIds()) {
            try {
                messagingTemplate.convertAndSendToUser(recipientId.toString(), NOTIFICATION_QUEUE, payload);
            } catch (MessagingException exception) {
                // Already stored, so the user still gets it over REST. Do not fail the original request.
                log.error("Failed to push notification {} to user {}", payload.id(), recipientId, exception);
            }
        }
    }
}
