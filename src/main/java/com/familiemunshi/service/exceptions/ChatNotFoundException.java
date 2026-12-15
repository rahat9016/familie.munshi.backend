package com.familiemunshi.service.exceptions;

import com.familiemunshi.common.exceptions.ResourceNotFoundException;

public class ChatNotFoundException extends ResourceNotFoundException {
    public ChatNotFoundException(Object... params) {
        super("chatNotFound", params);
    }
}
