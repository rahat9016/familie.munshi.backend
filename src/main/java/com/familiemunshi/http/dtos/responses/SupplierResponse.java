package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.entities.Supplier;
import com.familiemunshi.service.entities.SupplierBankAccount;
import com.familiemunshi.service.entities.SupplierDocument;
import com.familiemunshi.service.enums.SupplierState;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shape matches the admin panel's ISupplier. */
public record SupplierResponse(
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
        @JsonProperty("isAgent") boolean isAgent,
        @JsonProperty("isSupplier") boolean isSupplier,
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
        BankAccountResponse accountInfo,
        List<DocumentResponse> documents,
        Map<String, CellComment> cellComments,
        Instant createdAt,
        Instant modifiedAt,
        String createdBy
) {

    public static SupplierResponse of(Supplier s, SupplierBankAccount account, List<DocumentResponse> documents,
                                      Map<String, CellComment> comments) {
        return new SupplierResponse(
                s.id(), s.code(), s.name(), nz(s.email()), nz(s.contactNumber()), nz(s.address()),
                nz(s.address1()), s.state(), nz(s.country()), nz(s.portOfOrigin()), nz(s.typeOfProduct()),
                nz(s.businessPartnerType()), s.hasPlmAccess(), s.agent(), s.supplier(), s.compliant(),
                nz(s.branch()), nz(s.currency()), s.commission(), s.minOrderQuantity(), s.minOrderSurcharge(),
                nz(s.paymentTerms()), s.volumeCapacity(), nz(s.leadTime()), s.initialMoq(), s.reorderMoq(),
                s.position(), BankAccountResponse.of(account), documents == null ? List.of() : documents,
                comments == null ? Map.of() : comments, s.createdAt(), s.updatedAt(), nz(s.createdByName()));
    }

    /** "report.pdf" → "PDF", as the admin panel labels files. */
    static String extensionLabel(String fileName) {
        int i = fileName == null ? -1 : fileName.lastIndexOf('.');
        return i > 0 && i < fileName.length() - 1 ? fileName.substring(i + 1).toUpperCase(java.util.Locale.ROOT) : "FILE";
    }

    private static String nz(String v) {
        return v == null ? "" : v;
    }

    public record FileInfo(String name, String type, long size) {
    }

    public record DocumentResponse(
            UUID id,
            FileInfo file,
            String url,
            Instant addedAt,
            String addedBy,
            Map<String, CellComment> cellComments
    ) {
        public static DocumentResponse of(SupplierDocument d, String url, Map<String, CellComment> comments) {
            return new DocumentResponse(d.id(), new FileInfo(d.fileName(), extensionLabel(d.fileName()), d.sizeBytes()), url,
                    d.createdAt(), d.addedBy() == null ? "" : d.addedBy(), comments == null ? Map.of() : comments);
        }
    }

    public record BankAccountResponse(
            String accountHolder,
            String accountNumber,
            String bankNumber,
            String bankName,
            String iban,
            String swift,
            Instant savedAt,
            String savedBy
    ) {
        public static BankAccountResponse of(SupplierBankAccount a) {
            if (a == null) return null;
            return new BankAccountResponse(nz(a.accountHolder()), nz(a.accountNumber()), nz(a.bankNumber()),
                    nz(a.bankName()), nz(a.iban()), nz(a.swift()), a.savedAt(), nz(a.savedBy()));
        }
    }
}
