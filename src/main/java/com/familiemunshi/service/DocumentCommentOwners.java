package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.DocumentRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DocumentCommentOwners implements CellCommentOwnerResolver {

    private final DocumentRepository documents;

    @Override
    public Set<CellCommentOwnerType> ownerTypes() {
        return EnumSet.of(CellCommentOwnerType.DOCUMENT);
    }

    @Override
    public boolean exists(CellCommentOwnerType type, UUID ownerId) {
        return type == CellCommentOwnerType.DOCUMENT && documents.existsById(ownerId);
    }
}
