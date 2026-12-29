package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.http.dtos.requests.MaterialClassRequest;
import com.familiemunshi.http.dtos.responses.MaterialResponses.MaterialClassResponse;
import com.familiemunshi.jpa.daos.MaterialClassDao;
import com.familiemunshi.jpa.repositories.MaterialClassRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.support.PlmListService;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/** Material taxonomy → classes per material type. Deleting a class removes its sub classes (FK cascade). */
@Service
public class MaterialClassService extends PlmListService<MaterialClassDao, MaterialClassRequest, MaterialClassResponse> {

    private final MaterialClassRepository classes;

    public MaterialClassService(MaterialClassRepository repository, CellCommentService cellCommentService,
                                AttachmentService attachmentService) {
        super(repository, cellCommentService, attachmentService, CellCommentOwnerType.MATERIAL_CLASS, "materialClassNotFound");
        this.classes = repository;
    }

    @Override
    protected MaterialClassDao newRow(MaterialClassRequest r) {
        if (r.materialType() == null || r.materialType().isBlank() || r.name() == null || r.name().isBlank()) {
            throw new BadRequestException("materialClassFieldsRequired");
        }
        return MaterialClassDao.builder().materialType(r.materialType().trim()).name(r.name().trim()).build();
    }

    @Override
    protected void apply(MaterialClassDao row, MaterialClassRequest r) {
        if (r.materialType() != null && !r.materialType().isBlank()) row.setMaterialType(r.materialType().trim());
        if (r.name() != null) {
            if (r.name().isBlank()) throw new BadRequestException("materialClassFieldsRequired");
            row.setName(r.name().trim());
        }
    }

    @Override
    protected void validate(MaterialClassDao row, UUID selfId) {
        if (classes.existsByMaterialTypeAndNameIgnoreCaseAndIdNot(row.getMaterialType(), row.getName(),
                selfId == null ? new UUID(0, 0) : selfId)) {
            throw new ConflictException("materialClassAlreadyExists", new Object[]{row.getName(), row.getMaterialType()});
        }
    }

    @Override
    protected MaterialClassResponse toResponse(MaterialClassDao d, Map<String, CellComment> comments) {
        return new MaterialClassResponse(d.getId(), d.getMaterialType(), d.getName(), d.getPosition(), d.getCreatedAt(), comments);
    }
}
