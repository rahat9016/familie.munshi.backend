package com.familiemunshi.service.exceptions;

import com.familiemunshi.common.exceptions.ResourceNotFoundException;

public class SupplierNotFoundException extends ResourceNotFoundException {
    public SupplierNotFoundException(Object... params) {
        super("supplierNotFound", params);
    }
}
