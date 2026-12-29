package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.CareGeneralInfoRepository;
import com.familiemunshi.jpa.repositories.CareLabelRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CareLabelCommentOwners implements CellCommentOwnerResolver {

    private final CareLabelRepository labels;
    private final CareGeneralInfoRepository infos;

    @Override
    public Set<CellCommentOwnerType> ownerTypes() {
        return EnumSet.of(CellCommentOwnerType.CARE_LABEL, CellCommentOwnerType.CARE_GENERAL_INFO);
    }

    @Override
    public boolean exists(CellCommentOwnerType type, UUID ownerId) {
        return switch (type) {
            case CARE_LABEL -> labels.existsById(ownerId);
            case CARE_GENERAL_INFO -> infos.existsById(ownerId);
            default -> false;
        };
    }
}
