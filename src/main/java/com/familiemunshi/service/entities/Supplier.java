package com.familiemunshi.service.entities;

import com.familiemunshi.service.enums.SupplierState;
import lombok.Builder;
import lombok.With;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@With
@Builder
public record Supplier(
        UUID id,
        String code,
        String name,
        String email,
        String contactNumber,
        String address,
        String address1,
        SupplierState state,
        String country,
        String portOfOrigin,
        String typeOfProduct,
        String businessPartnerType,
        boolean hasPlmAccess,
        boolean agent,
        boolean supplier,
        boolean compliant,
        String branch,
        String currency,
        BigDecimal commission,
        int minOrderQuantity,
        BigDecimal minOrderSurcharge,
        String paymentTerms,
        int volumeCapacity,
        String leadTime,
        int initialMoq,
        int reorderMoq,
        int position,
        UUID createdBy,
        String createdByName,
        Instant createdAt,
        Instant updatedAt
) {
    public Supplier {
        if (state == null) state = SupplierState.PENDING;
        if (commission == null) commission = BigDecimal.ZERO;
        if (minOrderSurcharge == null) minOrderSurcharge = BigDecimal.ZERO;
    }

    /** New factory from the "New Factory" form: name + email; everything else defaulted. */
    public static Supplier newDraft(String name, String email) {
        return Supplier.builder()
                .name(name.trim())
                .email(email == null ? null : email.trim())
                .state(SupplierState.PENDING)
                .supplier(true)
                .build();
    }
}
