package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.http.dtos.requests.MaterialSubClassRequest;
import com.familiemunshi.http.dtos.responses.MaterialResponses.MaterialSubClassResponse;
import com.familiemunshi.jpa.daos.MaterialSubClassDao;
import com.familiemunshi.jpa.repositories.MaterialClassRepository;
import com.familiemunshi.jpa.repositories.MaterialSubClassRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.support.PlmListService;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/** Material taxonomy → sub classes; each belongs to one class. */
@Service
public class MaterialSubClassService extends PlmListService<MaterialSubClassDao, MaterialSubClassRequest, MaterialSubClassResponse> {

    private final MaterialSubClassRepository subClasses;
    private final MaterialClassRepository classes;

    public MaterialSubClassService(MaterialSubClassRepository repository, MaterialClassRepository classes,
                                   CellCommentService cellCommentService, AttachmentService attachmentService) {
        super(repository, cellCommentService, attachmentService, CellCommentOwnerType.MATERIAL_SUB_CLASS,
                "materialSubClassNotFound");
        this.subClasses = repository;
        this.classes = classes;
    }

    @Override
    protected MaterialSubClassDao newRow(MaterialSubClassRequest r) {
        if (r.classId() == null || r.name() == null || r.name().isBlank()) {
            throw new BadRequestException("materialSubClassFieldsRequired");
        }
        MaterialSubClassDao row = MaterialSubClassDao.builder().name(r.name().trim()).build();
        setClass(row, r.classId());
        return row;
    }

    @Override
    protected void apply(MaterialSubClassDao row, MaterialSubClassRequest r) {
        if (r.classId() != null) setClass(row, r.classId());
        if (r.name() != null) {
            if (r.name().isBlank()) throw new BadRequestException("materialSubClassFieldsRequired");
            row.setName(r.name().trim());
        }
    }

    private void setClass(MaterialSubClassDao row, UUID classId) {
        if (!classes.existsById(classId)) throw new ResourceNotFoundException("materialClassNotFound", classId);
        row.setClassId(classId);
    }

    @Override
    protected void validate(MaterialSubClassDao row, UUID selfId) {
        if (subClasses.existsByClassIdAndNameIgnoreCaseAndIdNot(row.getClassId(), row.getName(),
                selfId == null ? new UUID(0, 0) : selfId)) {
            throw new ConflictException("materialSubClassAlreadyExists", new Object[]{row.getName()});
        }
    }

    @Override
    protected MaterialSubClassResponse toResponse(MaterialSubClassDao d, Map<String, CellComment> comments) {
        return new MaterialSubClassResponse(d.getId(), d.getClassId(), d.getName(), d.getPosition(), d.getCreatedAt(), comments);
    }
}
