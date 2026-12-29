package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.utils.Positions;
import com.familiemunshi.http.dtos.requests.SizeRequest;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.SizeResponse;
import com.familiemunshi.jpa.daos.SizeDao;
import com.familiemunshi.jpa.repositories.SizeRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Size library → Sizes ("XL", "32" …) with regional labels. */
@Service
@Transactional
@RequiredArgsConstructor
public class SizeService {

    private static final CellCommentOwnerType OWNER = CellCommentOwnerType.SIZE;

    private final SizeRepository repository;
    private final CellCommentService cellCommentService;
    private final AttachmentService attachmentService;

    @Transactional(readOnly = true)
    public List<SizeResponse> list() {
        List<SizeDao> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Map<UUID, Map<String, CellComment>> comments =
                cellCommentService.forOwners(OWNER, rows.stream().map(SizeDao::getId).toList());
        return rows.stream().map(r -> toResponse(r, comments.get(r.getId()))).toList();
    }

    public SizeResponse create(SizeRequest request) {
        if (request.name() == null || request.name().isBlank() || request.dimensionType() == null) {
            throw new BadRequestException("sizeNameAndDimensionRequired");
        }
        SizeDao dao = SizeDao.builder()
                .name(request.name().trim())
                .dimensionType(request.dimensionType())
                .sizeTypes(cleanTypes(request.sizeTypes()))
                .priceTag(Boolean.TRUE.equals(request.priceTag()))
                .position(repository.maxPosition() + 1)
                .build();
        requireUnique(dao, new UUID(0, 0));
        return toResponse(repository.saveAndFlush(dao), null);
    }

    public SizeResponse update(UUID id, SizeRequest request) {
        SizeDao dao = find(id);
        if (request.name() != null) {
            if (request.name().isBlank()) throw new BadRequestException("sizeNameAndDimensionRequired");
            dao.setName(request.name().trim());
        }
        if (request.dimensionType() != null) dao.setDimensionType(request.dimensionType());
        if (request.sizeTypes() != null) dao.setSizeTypes(cleanTypes(request.sizeTypes()));
        if (request.priceTag() != null) dao.setPriceTag(request.priceTag());
        requireUnique(dao, id);
        SizeDao saved = repository.saveAndFlush(dao);
        return toResponse(saved, cellCommentService.forOwners(OWNER, List.of(id)).get(id));
    }

    public void delete(UUID id) {
        repository.delete(find(id));
        cellCommentService.deleteForOwners(OWNER, List.of(id));
        attachmentService.deleteForOwners(OWNER, List.of(id));
    }

    public List<SizeResponse> reorder(List<UUID> ids) {
        List<SizeDao> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Positions.apply(rows, ids, SizeDao::getId, SizeDao::setPosition, "invalidSizeLibraryOrder");
        repository.saveAllAndFlush(rows);
        return list();
    }


    private SizeDao find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("sizeNotFound", id));
    }

    private void requireUnique(SizeDao dao, UUID selfId) {
        if (repository.existsByDimensionTypeAndNameIgnoreCaseAndIdNot(dao.getDimensionType(), dao.getName(), selfId)) {
            throw new ConflictException("sizeAlreadyExists", new Object[]{dao.getName(), dao.getDimensionType()});
        }
    }

    /** Keeps filled labels only, in the fixed region order. */
    private static Map<String, String> cleanTypes(Map<String, String> types) {
        Map<String, String> out = new LinkedHashMap<>();
        if (types == null) return out;
        for (String key : List.of("D", "US", "UK", "F", "AUS", "ASIAN")) {
            String v = types.get(key);
            if (v != null && !v.isBlank()) out.put(key, v.trim());
        }
        return out;
    }

    private static SizeResponse toResponse(SizeDao d, Map<String, CellComment> comments) {
        return new SizeResponse(d.getId(), d.getName(), d.getDimensionType(), d.getSizeTypes(), d.isPriceTag(),
                d.getPosition(), comments == null ? Map.of() : comments, d.getCreatedAt());
    }
}
