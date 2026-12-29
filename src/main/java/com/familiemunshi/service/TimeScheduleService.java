package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.http.dtos.requests.TimeScheduleRequest;
import com.familiemunshi.http.dtos.responses.PlaybookResponses.TimeScheduleResponse;
import com.familiemunshi.jpa.daos.TimeScheduleDao;
import com.familiemunshi.jpa.repositories.TimeScheduleRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.support.PlmListService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Development playbook → Milestones: one time schedule per collection drop. */
@Service
public class TimeScheduleService extends PlmListService<TimeScheduleDao, TimeScheduleRequest, TimeScheduleResponse> {

    private final TimeScheduleRepository schedules;

    public TimeScheduleService(TimeScheduleRepository repository, CellCommentService cellCommentService,
                               AttachmentService attachmentService) {
        super(repository, cellCommentService, attachmentService, CellCommentOwnerType.TIME_SCHEDULE, "timeScheduleNotFound");
        this.schedules = repository;
    }

    @Override
    protected TimeScheduleDao newRow(TimeScheduleRequest r) {
        if (r.name() == null || r.name().isBlank() || r.collectionType() == null) {
            throw new BadRequestException("timeScheduleFieldsRequired");
        }
        TimeScheduleDao row = TimeScheduleDao.builder().name(r.name().trim()).collectionType(r.collectionType()).build();
        apply(row, r);
        return row;
    }

    @Override
    protected void apply(TimeScheduleDao row, TimeScheduleRequest r) {
        if (r.name() != null) {
            if (r.name().isBlank()) throw new BadRequestException("timeScheduleFieldsRequired");
            row.setName(r.name().trim());
        }
        if (r.collectionType() != null) row.setCollectionType(r.collectionType());
        if (r.quarter() != null) row.setQuarter(r.quarter());
        if (r.description() != null) row.setDescription(r.description().trim());
        if (r.dates() != null) {
            Map<String, String> dates = new LinkedHashMap<>();
            r.dates().forEach((k, v) -> {
                String value = v == null ? "" : v.trim();
                if (!value.isEmpty()) {
                    try {
                        LocalDate.parse(value);
                    } catch (DateTimeParseException e) {
                        throw new BadRequestException("invalidMilestoneDate", k);
                    }
                }
                dates.put(k, value);
            });
            row.setDates(dates);
        }
    }

    @Override
    protected void validate(TimeScheduleDao row, UUID selfId) {
        if (schedules.existsByNameIgnoreCaseAndIdNot(row.getName(), selfId == null ? new UUID(0, 0) : selfId)) {
            throw new ConflictException("timeScheduleAlreadyExists", new Object[]{row.getName()});
        }
    }

    @Override
    protected TimeScheduleResponse toResponse(TimeScheduleDao d, Map<String, CellComment> comments) {
        return new TimeScheduleResponse(d.getId(), d.getName(), d.getCollectionType(), d.getQuarter(), d.getDescription(),
                d.getDates(), d.getPosition(), d.getCreatedAt(), d.getUpdatedAt(), comments);
    }
}
