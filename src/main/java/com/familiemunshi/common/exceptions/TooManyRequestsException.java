package com.familiemunshi.common.exceptions;

public class TooManyRequestsException extends BusinessException {
    public TooManyRequestsException(String messageKey) {
        super(messageKey);
    }
}
