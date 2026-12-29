package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.http.dtos.requests.PlaybookOptionRequest;
import com.familiemunshi.http.dtos.responses.PlaybookResponses.PlaybookOptionResponse;
import com.familiemunshi.jpa.daos.PlaybookOptionDao;
import com.familiemunshi.jpa.repositories.PlaybookOptionRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.support.PlmListService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Development playbook → Others: values of custom option lists ("Slim" in "Fit"). */
@Service
public class PlaybookOptionService extends PlmListService<PlaybookOptionDao, PlaybookOptionRequest, PlaybookOptionResponse> {

    private final PlaybookOptionRepository options;
    private final PlmImageService plmImageService;

    public PlaybookOptionService(PlaybookOptionRepository repository, CellCommentService cellCommentService,
                                 AttachmentService attachmentService, PlmImageService plmImageService) {
        super(repository, cellCommentService, attachmentService, CellCommentOwnerType.PLAYBOOK_OPTION, "playbookOptionNotFound");
        this.options = repository;
        this.plmImageService = plmImageService;
    }

    @Override
    protected PlaybookOptionDao newRow(PlaybookOptionRequest r) {
        if (blank(r.name()) || blank(r.type()) || r.applicationArea() == null) {
            throw new BadRequestException("playbookOptionFieldsRequired");
        }
        PlaybookOptionDao row = PlaybookOptionDao.builder()
                .name(r.name().trim()).type(r.type().trim()).applicationArea(r.applicationArea()).build();
        apply(row, r);
        return row;
    }

    @Override
    protected void apply(PlaybookOptionDao row, PlaybookOptionRequest r) {
        if (r.name() != null) {
            if (blank(r.name())) throw new BadRequestException("playbookOptionFieldsRequired");
            row.setName(r.name().trim());
        }
        if (r.type() != null) {
            if (blank(r.type())) throw new BadRequestException("playbookOptionFieldsRequired");
            row.setType(r.type().trim());
        }
        if (r.applicationArea() != null) row.setApplicationArea(r.applicationArea());
        if (r.description() != null) row.setDescription(r.description().trim());
        if (r.images() != null) {
            List<String> keys = new ArrayList<>();
            for (String image : r.images()) {
                String key = plmImageService.toKey(image);
                if (key != null && !key.isEmpty() && !keys.contains(key)) keys.add(key);
            }
            row.setImageKeys(keys);
        }
    }

    @Override
    protected void validate(PlaybookOptionDao row, UUID selfId) {
        if (options.existsByTypeIgnoreCaseAndNameIgnoreCaseAndIdNot(row.getType(), row.getName(),
                selfId == null ? new UUID(0, 0) : selfId)) {
            throw new ConflictException("playbookOptionAlreadyExists", new Object[]{row.getName(), row.getType()});
        }
    }

    @Override
    protected PlaybookOptionResponse toResponse(PlaybookOptionDao d, Map<String, CellComment> comments) {
        return new PlaybookOptionResponse(d.getId(), d.getName(), d.getType(), d.getApplicationArea(), d.getDescription(),
                d.getImageKeys().stream().map(plmImageService::url).toList(), d.getPosition(), d.getCreatedAt(), comments);
    }

    private static boolean blank(String v) {
        return v == null || v.isBlank();
    }
}
