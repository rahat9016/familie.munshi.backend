package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.MaterialClassRepository;
import com.familiemunshi.jpa.repositories.MaterialRepository;
import com.familiemunshi.jpa.repositories.MaterialSubClassRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class MaterialCommentOwners implements CellCommentOwnerResolver {

    private final MaterialRepository materials;
    private final MaterialClassRepository classes;
    private final MaterialSubClassRepository subClasses;

    @Override
    public Set<CellCommentOwnerType> ownerTypes() {
        return EnumSet.of(CellCommentOwnerType.MATERIAL, CellCommentOwnerType.MATERIAL_CLASS,
                CellCommentOwnerType.MATERIAL_SUB_CLASS);
    }

    @Override
    public boolean exists(CellCommentOwnerType type, UUID ownerId) {
        return switch (type) {
            case MATERIAL -> materials.existsById(ownerId);
            case MATERIAL_CLASS -> classes.existsById(ownerId);
            case MATERIAL_SUB_CLASS -> subClasses.existsById(ownerId);
            default -> false;
        };
    }
}
