package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.ColorwayRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ColorwayCommentOwners implements CellCommentOwnerResolver {

    private final ColorwayRepository colorways;

    @Override
    public Set<CellCommentOwnerType> ownerTypes() {
        return EnumSet.of(CellCommentOwnerType.COLORWAY);
    }

    @Override
    public boolean exists(CellCommentOwnerType type, UUID ownerId) {
        return type == CellCommentOwnerType.COLORWAY && colorways.existsById(ownerId);
    }
}
