package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.StyleRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class StyleCommentOwners implements CellCommentOwnerResolver {

    private final StyleRepository styles;

    @Override
    public Set<CellCommentOwnerType> ownerTypes() {
        return EnumSet.of(CellCommentOwnerType.STYLE);
    }

    @Override
    public boolean exists(CellCommentOwnerType type, UUID ownerId) {
        return type == CellCommentOwnerType.STYLE && styles.existsById(ownerId);
    }
}
