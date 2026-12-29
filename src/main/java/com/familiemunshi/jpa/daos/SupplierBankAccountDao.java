package com.familiemunshi.jpa.daos;

import com.familiemunshi.common.configs.EncryptedStringConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/** 1:1 with suppliers; deleted with the supplier (ON DELETE CASCADE). */
@Entity
@Table(name = "supplier_bank_accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupplierBankAccountDao {

    @Id
    @Column(name = "supplier_id", nullable = false, updatable = false)
    private UUID supplierId;

    @Column(name = "account_holder", length = 200)
    private String accountHolder;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "account_number_enc", length = 512)
    private String accountNumber;

    @Column(name = "bank_number", length = 100)
    private String bankNumber;

    @Column(name = "bank_name", length = 200)
    private String bankName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "iban_enc", length = 512)
    private String iban;

    @Column(length = 50)
    private String swift;

    @Column(name = "saved_at")
    private Instant savedAt;

    @Column(name = "saved_by", length = 200)
    private String savedBy;
}
