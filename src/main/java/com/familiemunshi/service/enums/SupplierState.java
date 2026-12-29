package com.familiemunshi.service.enums;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Arrays;

/** Supplier approval state. JSON and storage use the enum name. */
public enum SupplierState {
    APPROVED, PENDING, INACTIVE;

    @JsonCreator
    public static SupplierState from(String value) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim();
        return Arrays.stream(values())
                .filter(s -> s.name().equalsIgnoreCase(v))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("invalidSupplierState", value));
    }
}
