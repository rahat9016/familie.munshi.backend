package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.utils.Positions;
import com.familiemunshi.http.dtos.requests.PomRequest;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.PomResponse;
import com.familiemunshi.jpa.daos.PomDao;
import com.familiemunshi.jpa.repositories.PomRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Size library → POMs (points of measure). */
@Service
@Transactional
@RequiredArgsConstructor
public class PomService {

    private static final CellCommentOwnerType OWNER = CellCommentOwnerType.POM;

    private final PomRepository repository;
    private final CellCommentService cellCommentService;
    private final AttachmentService attachmentService;
    private final PlmImageService plmImageService;

    @Transactional(readOnly = true)
    public List<PomResponse> list() {
        List<PomDao> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Map<UUID, Map<String, CellComment>> comments =
                cellCommentService.forOwners(OWNER, rows.stream().map(PomDao::getId).toList());
        return rows.stream().map(r -> toResponse(r, comments.get(r.getId()))).toList();
    }

    public PomResponse create(PomRequest request) {
        if (request.code() == null || request.code().isBlank()) throw new BadRequestException("pomCodeRequired");
        PomDao dao = PomDao.builder()
                .code(request.code().trim())
                .description(request.description() == null ? "" : request.description().trim())
                .imageKey(emptyToNull(plmImageService.toKey(request.image())))
                .active(request.active() == null || request.active())
                .position(repository.maxPosition() + 1)
                .build();
        requireUnique(dao.getCode(), new UUID(0, 0));
        return toResponse(repository.saveAndFlush(dao), null);
    }

    public PomResponse update(UUID id, PomRequest request) {
        PomDao dao = find(id);
        if (request.code() != null) {
            if (request.code().isBlank()) throw new BadRequestException("pomCodeRequired");
            requireUnique(request.code().trim(), id);
            dao.setCode(request.code().trim());
        }
        if (request.description() != null) dao.setDescription(request.description().trim());
        String image = plmImageService.toKey(request.image());
        if (image != null) dao.setImageKey(emptyToNull(image));
        if (request.active() != null) dao.setActive(request.active());
        return toResponse(repository.saveAndFlush(dao), cellCommentService.forOwners(OWNER, List.of(id)).get(id));
    }

    public void delete(UUID id) {
        repository.delete(find(id));
        cellCommentService.deleteForOwners(OWNER, List.of(id));
        attachmentService.deleteForOwners(OWNER, List.of(id));
    }

    public List<PomResponse> reorder(List<UUID> ids) {
        List<PomDao> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Positions.apply(rows, ids, PomDao::getId, PomDao::setPosition, "invalidSizeLibraryOrder");
        repository.saveAllAndFlush(rows);
        return list();
    }


    private PomDao find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("pomNotFound", id));
    }

    private void requireUnique(String code, UUID selfId) {
        if (repository.existsByCodeIgnoreCaseAndIdNot(code, selfId)) {
            throw new ConflictException("pomAlreadyExists", new Object[]{code});
        }
    }

    static String emptyToNull(String v) {
        return v == null || v.isEmpty() ? null : v;
    }

    private PomResponse toResponse(PomDao d, Map<String, CellComment> comments) {
        return new PomResponse(d.getId(), d.getCode(), d.getDescription(), plmImageService.url(d.getImageKey()),
                d.isActive(), d.getPosition(), comments == null ? Map.of() : comments, d.getCreatedAt());
    }
}
