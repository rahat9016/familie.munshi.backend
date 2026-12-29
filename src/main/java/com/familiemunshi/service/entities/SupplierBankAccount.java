package com.familiemunshi.service.entities;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record SupplierBankAccount(
        UUID supplierId,
        String accountHolder,
        String accountNumber,
        String bankNumber,
        String bankName,
        String iban,
        String swift,
        Instant savedAt,
        String savedBy
) {
}
