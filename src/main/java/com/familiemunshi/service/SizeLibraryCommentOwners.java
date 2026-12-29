package com.familiemunshi.service;

import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SizeLibraryCommentOwners implements CellCommentOwnerResolver {

    private final com.familiemunshi.jpa.repositories.SizeRepository sizes;
    private final com.familiemunshi.jpa.repositories.SizeRangeRepository ranges;
    private final com.familiemunshi.jpa.repositories.PomRepository poms;
    private final com.familiemunshi.jpa.repositories.SizeChartTemplateRepository templates;

    @Override
    public Set<CellCommentOwnerType> ownerTypes() {
        return EnumSet.of(CellCommentOwnerType.SIZE, CellCommentOwnerType.SIZE_RANGE,
                CellCommentOwnerType.POM, CellCommentOwnerType.SIZE_CHART_TEMPLATE);
    }

    @Override
    public boolean exists(CellCommentOwnerType type, UUID ownerId) {
        return switch (type) {
            case SIZE -> sizes.existsById(ownerId);
            case SIZE_RANGE -> ranges.existsById(ownerId);
            case POM -> poms.existsById(ownerId);
            case SIZE_CHART_TEMPLATE -> templates.existsById(ownerId);
            default -> false;
        };
    }
}
