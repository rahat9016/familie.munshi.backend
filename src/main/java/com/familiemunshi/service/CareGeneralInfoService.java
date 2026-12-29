package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.http.dtos.requests.CareGeneralInfoRequest;
import com.familiemunshi.http.dtos.responses.CareLabelResponses.CareGeneralInfoResponse;
import com.familiemunshi.jpa.daos.CareGeneralInfoDao;
import com.familiemunshi.jpa.repositories.CareGeneralInfoRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.support.PlmListService;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/** Care label catalog → General Info ("G01", "G02" …). */
@Service
public class CareGeneralInfoService extends PlmListService<CareGeneralInfoDao, CareGeneralInfoRequest, CareGeneralInfoResponse> {

    private final CareGeneralInfoRepository infos;

    public CareGeneralInfoService(CareGeneralInfoRepository repository, CellCommentService cellCommentService,
                                  AttachmentService attachmentService) {
        super(repository, cellCommentService, attachmentService, CellCommentOwnerType.CARE_GENERAL_INFO,
                "careGeneralInfoNotFound");
        this.infos = repository;
    }

    @Override
    protected CareGeneralInfoDao newRow(CareGeneralInfoRequest r) {
        if (r.name() == null || r.name().isBlank() || r.purpose() == null) {
            throw new BadRequestException("careGeneralInfoFieldsRequired");
        }
        CareGeneralInfoDao row = CareGeneralInfoDao.builder()
                .code(String.format("G%02d", infos.nextCode()))
                .name(r.name().trim())
                .purpose(r.purpose())
                .build();
        apply(row, r);
        return row;
    }

    @Override
    protected void apply(CareGeneralInfoDao row, CareGeneralInfoRequest r) {
        if (r.name() != null) {
            if (r.name().isBlank()) throw new BadRequestException("careGeneralInfoFieldsRequired");
            row.setName(r.name().trim());
        }
        if (r.infoType() != null) row.setInfoType(r.infoType().trim());
        if (r.purpose() != null) row.setPurpose(r.purpose());
    }

    @Override
    protected void validate(CareGeneralInfoDao row, UUID selfId) {
        if (infos.existsByNameIgnoreCaseAndIdNot(row.getName(), selfId == null ? new UUID(0, 0) : selfId)) {
            throw new ConflictException("careGeneralInfoAlreadyExists", new Object[]{row.getName()});
        }
    }

    @Override
    protected CareGeneralInfoResponse toResponse(CareGeneralInfoDao d, Map<String, CellComment> comments) {
        return new CareGeneralInfoResponse(d.getId(), d.getCode(), d.getName(), d.getInfoType(), d.getPurpose(),
                d.getPosition(), d.getUpdatedAt(), comments);
    }
}
