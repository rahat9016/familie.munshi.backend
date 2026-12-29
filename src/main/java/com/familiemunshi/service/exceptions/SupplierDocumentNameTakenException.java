package com.familiemunshi.service.exceptions;

import com.familiemunshi.common.exceptions.ConflictException;

public class SupplierDocumentNameTakenException extends ConflictException {
    public SupplierDocumentNameTakenException(Object... params) {
        super("supplierDocumentNameTaken", params);
    }
}
