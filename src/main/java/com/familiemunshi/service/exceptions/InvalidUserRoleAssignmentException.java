package com.familiemunshi.service.exceptions;

import com.familiemunshi.common.exceptions.BusinessException;

public class InvalidUserRoleAssignmentException extends BusinessException {

    public InvalidUserRoleAssignmentException(Object... params) {
        super("invalidUserRoleAssignment", params);
    }
}
