package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.PlaybookOptionRepository;
import com.familiemunshi.jpa.repositories.TimeScheduleRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PlaybookCommentOwners implements CellCommentOwnerResolver {

    private final TimeScheduleRepository schedules;
    private final PlaybookOptionRepository options;

    @Override
    public Set<CellCommentOwnerType> ownerTypes() {
        return EnumSet.of(CellCommentOwnerType.TIME_SCHEDULE, CellCommentOwnerType.PLAYBOOK_OPTION);
    }

    @Override
    public boolean exists(CellCommentOwnerType type, UUID ownerId) {
        return switch (type) {
            case TIME_SCHEDULE -> schedules.existsById(ownerId);
            case PLAYBOOK_OPTION -> options.existsById(ownerId);
            default -> false;
        };
    }
}
