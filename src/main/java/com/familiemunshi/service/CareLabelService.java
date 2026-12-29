package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.http.dtos.requests.CareLabelRequest;
import com.familiemunshi.http.dtos.responses.CareLabelResponses.CareLabelResponse;
import com.familiemunshi.jpa.daos.CareLabelDao;
import com.familiemunshi.jpa.repositories.CareLabelRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.support.PlmListService;
import org.springframework.stereotype.Service;

import java.util.*;

/** Care label catalog → Care Info (used by BOM → Care & Composition). */
@Service
public class CareLabelService extends PlmListService<CareLabelDao, CareLabelRequest, CareLabelResponse> {

    private final CareLabelRepository labels;
    private final PlmImageService plmImageService;

    public CareLabelService(CareLabelRepository repository, CellCommentService cellCommentService,
                            AttachmentService attachmentService, PlmImageService plmImageService) {
        super(repository, cellCommentService, attachmentService, CellCommentOwnerType.CARE_LABEL, "careLabelNotFound");
        this.labels = repository;
        this.plmImageService = plmImageService;
    }

    @Override
    protected CareLabelDao newRow(CareLabelRequest r) {
        if (blank(r.name()) || r.careType() == null || r.purpose() == null) {
            throw new BadRequestException("careLabelFieldsRequired");
        }
        CareLabelDao row = CareLabelDao.builder()
                .code(String.valueOf(labels.nextCode()))
                .name(r.name().trim())
                .careType(r.careType())
                .purpose(r.purpose())
                .build();
        apply(row, r);
        return row;
    }

    @Override
    protected void apply(CareLabelDao row, CareLabelRequest r) {
        if (r.name() != null) {
            if (blank(r.name())) throw new BadRequestException("careLabelFieldsRequired");
            row.setName(r.name().trim());
        }
        if (r.careType() != null) row.setCareType(r.careType());
        if (r.purpose() != null) row.setPurpose(r.purpose());
        if (r.symbol() != null) row.setSymbol(r.symbol().trim());
        if (r.german() != null) row.setGerman(r.german().trim());
        if (r.english() != null) row.setEnglish(r.english().trim());
        if (r.languages() != null) row.setLanguages(new ArrayList<>(new LinkedHashSet<>(r.languages())));
        if (r.translations() != null) row.setTranslations(new LinkedHashMap<>(r.translations()));
        String image = plmImageService.toKey(r.image());
        if (image != null) row.setImageKey(image.isEmpty() ? null : image);
        if (r.active() != null) row.setActive(r.active());
    }

    @Override
    protected void validate(CareLabelDao row, UUID selfId) {
        if (labels.existsByNameIgnoreCaseAndCareTypeAndIdNot(row.getName(), row.getCareType(),
                selfId == null ? new UUID(0, 0) : selfId)) {
            throw new ConflictException("careLabelAlreadyExists", new Object[]{row.getName(), row.getCareType()});
        }
    }

    @Override
    protected CareLabelResponse toResponse(CareLabelDao d, Map<String, CellComment> comments) {
        return new CareLabelResponse(d.getId(), d.getCode(), d.getName(), d.getCareType(), d.getPurpose(), d.getSymbol(),
                d.getGerman(), d.getEnglish(), d.getLanguages(), d.getTranslations(), plmImageService.url(d.getImageKey()),
                d.isActive(), d.getPosition(), d.getUpdatedAt(), comments);
    }

    private static boolean blank(String v) {
        return v == null || v.isBlank();
    }
}
