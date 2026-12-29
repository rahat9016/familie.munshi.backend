package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.SupplierDocumentRepository;
import com.familiemunshi.jpa.repositories.SupplierRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SupplierCommentOwners implements CellCommentOwnerResolver {

    private final SupplierRepository supplierRepository;
    private final SupplierDocumentRepository documentRepository;

    @Override
    public Set<CellCommentOwnerType> ownerTypes() {
        return EnumSet.of(CellCommentOwnerType.SUPPLIER, CellCommentOwnerType.SUPPLIER_DOCUMENT);
    }

    @Override
    public boolean exists(CellCommentOwnerType type, UUID ownerId) {
        return switch (type) {
            case SUPPLIER -> supplierRepository.existsById(ownerId);
            case SUPPLIER_DOCUMENT -> documentRepository.existsById(ownerId);
            default -> false;
        };
    }
}
