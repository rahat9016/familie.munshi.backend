package com.familiemunshi.common.component;

import com.familiemunshi.http.dtos.responses.ChatMessageResponse;
import com.familiemunshi.service.entities.ChatPush;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import static com.familiemunshi.common.utils.Constants.CHAT_QUEUE;

/** Delivers committed chat messages to the visitor and to the staff allowed to read the chat. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatPushListener {

    private final SimpMessagingTemplate messagingTemplate;

    @TransactionalEventListener
    public void push(ChatPush push) {
        ChatMessageResponse payload = ChatMessageResponse.from(push.message());

        for (String recipient : push.recipients()) {
            try {
                messagingTemplate.convertAndSendToUser(recipient, CHAT_QUEUE, payload);
            } catch (MessagingException exception) {
                // Already stored, so it is still returned over REST. Do not fail the original request.
                log.error("Failed to push chat message {} to {}", payload.id(), recipient, exception);
            }
        }
    }
}
