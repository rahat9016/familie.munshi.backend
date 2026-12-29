package com.familiemunshi.service.exceptions;

import com.familiemunshi.common.exceptions.ConflictException;

public class SupplierAlreadyExistsException extends ConflictException {
    public SupplierAlreadyExistsException(Object... params) {
        super("supplierAlreadyExists", params);
    }
}
