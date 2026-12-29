package com.familiemunshi.service.exceptions;

import com.familiemunshi.common.exceptions.ResourceNotFoundException;

public class SupplierDocumentNotFoundException extends ResourceNotFoundException {
    public SupplierDocumentNotFoundException(Object... params) {
        super("supplierDocumentNotFound", params);
    }
}
