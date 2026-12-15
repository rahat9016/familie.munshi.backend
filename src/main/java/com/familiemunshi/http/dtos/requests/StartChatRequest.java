package com.familiemunshi.http.dtos.requests;

import com.familiemunshi.service.entities.StartChat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(name = "StartChatRequest", description = "Only message is required. Guests may add contact details. "
        + "For logged-in visitors name, email and phone are taken from the account and ignored here.")
public class StartChatRequest {

    @Size(max = 250, message = "Name cannot exceed 250 characters")
    private String name;

    @Size(max = 255, message = "Email cannot exceed 255 characters")
    @Email(message = "Email should be valid")
    private String email;

    @Size(max = 20, message = "Phone cannot exceed 20 characters")
    private String phone;

    @NotBlank(message = "Message is required")
    @Size(max = 2000, message = "Message cannot exceed 2000 characters")
    private String message;

    public StartChat toEntity(String ipAddress, String userAgent) {
        return StartChat.builder()
                .name(name)
                .email(email)
                .phone(phone)
                .message(message)
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .build();
    }
}
