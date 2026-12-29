package com.familiemunshi.mapper;

import com.familiemunshi.jpa.daos.SupplierBankAccountDao;
import com.familiemunshi.jpa.daos.SupplierDao;
import com.familiemunshi.jpa.daos.SupplierDocumentDao;
import com.familiemunshi.service.entities.Supplier;
import com.familiemunshi.service.entities.SupplierBankAccount;
import com.familiemunshi.service.entities.SupplierDocument;

public class SupplierMapper {

    private SupplierMapper() {
        throw new IllegalStateException("Utility class should not be instantiated");
    }

    public static Supplier toEntity(SupplierDao d) {
        if (d == null) return null;
        return Supplier.builder()
                .id(d.getId()).code(d.getCode()).name(d.getName()).email(d.getEmail())
                .contactNumber(d.getContactNumber()).address(d.getAddress()).address1(d.getAddress1())
                .state(d.getState()).country(d.getCountry()).portOfOrigin(d.getPortOfOrigin())
                .typeOfProduct(d.getTypeOfProduct()).businessPartnerType(d.getBusinessPartnerType())
                .hasPlmAccess(d.isHasPlmAccess()).agent(d.isAgent()).supplier(d.isSupplier())
                .compliant(d.isCompliant()).branch(d.getBranch()).currency(d.getCurrency())
                .commission(d.getCommission()).minOrderQuantity(d.getMinOrderQuantity())
                .minOrderSurcharge(d.getMinOrderSurcharge()).paymentTerms(d.getPaymentTerms())
                .volumeCapacity(d.getVolumeCapacity()).leadTime(d.getLeadTime())
                .initialMoq(d.getInitialMoq()).reorderMoq(d.getReorderMoq()).position(d.getPosition())
                .createdBy(d.getCreatedBy()).createdByName(d.getCreatedByName())
                .createdAt(d.getCreatedAt()).updatedAt(d.getUpdatedAt())
                .build();
    }

    public static SupplierDao toDao(Supplier s) {
        if (s == null) return null;
        return SupplierDao.builder()
                .id(s.id()).code(s.code()).name(s.name()).email(s.email())
                .contactNumber(s.contactNumber()).address(s.address()).address1(s.address1())
                .state(s.state()).country(s.country()).portOfOrigin(s.portOfOrigin())
                .typeOfProduct(s.typeOfProduct()).businessPartnerType(s.businessPartnerType())
                .hasPlmAccess(s.hasPlmAccess()).agent(s.agent()).supplier(s.supplier())
                .compliant(s.compliant()).branch(s.branch()).currency(s.currency())
                .commission(s.commission()).minOrderQuantity(s.minOrderQuantity())
                .minOrderSurcharge(s.minOrderSurcharge()).paymentTerms(s.paymentTerms())
                .volumeCapacity(s.volumeCapacity()).leadTime(s.leadTime())
                .initialMoq(s.initialMoq()).reorderMoq(s.reorderMoq()).position(s.position())
                .createdBy(s.createdBy()).createdByName(s.createdByName())
                .createdAt(s.createdAt()).updatedAt(s.updatedAt())
                .build();
    }

    public static SupplierDocument toEntity(SupplierDocumentDao d) {
        if (d == null) return null;
        return SupplierDocument.builder()
                .id(d.getId()).supplierId(d.getSupplierId()).fileKey(d.getFileKey())
                .fileName(d.getFileName()).contentType(d.getContentType()).sizeBytes(d.getSizeBytes())
                .position(d.getPosition()).addedBy(d.getAddedBy()).createdAt(d.getCreatedAt())
                .build();
    }

    public static SupplierBankAccount toEntity(SupplierBankAccountDao d) {
        if (d == null) return null;
        return SupplierBankAccount.builder()
                .supplierId(d.getSupplierId()).accountHolder(d.getAccountHolder())
                .accountNumber(d.getAccountNumber()).bankNumber(d.getBankNumber())
                .bankName(d.getBankName()).iban(d.getIban()).swift(d.getSwift())
                .savedAt(d.getSavedAt()).savedBy(d.getSavedBy())
                .build();
    }
}
