package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.utils.Positions;
import com.familiemunshi.http.dtos.requests.SizeRangeRequest;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.SizeRangeResponse;
import com.familiemunshi.jpa.daos.SizeRangeDao;
import com.familiemunshi.jpa.repositories.SizeChartTemplateRepository;
import com.familiemunshi.jpa.repositories.SizeRangeRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

import static com.familiemunshi.service.PomService.emptyToNull;

/** Size library → Size ranges: size picks per dimension, grading rows, approval. */
@Service
@Transactional
@RequiredArgsConstructor
public class SizeRangeService {

    private static final CellCommentOwnerType OWNER = CellCommentOwnerType.SIZE_RANGE;

    private final SizeRangeRepository repository;
    private final SizeChartTemplateRepository templateRepository;
    private final CellCommentService cellCommentService;
    private final AttachmentService attachmentService;
    private final PlmImageService plmImageService;

    @Transactional(readOnly = true)
    public List<SizeRangeResponse> list() {
        List<SizeRangeDao> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Map<UUID, Map<String, CellComment>> comments =
                cellCommentService.forOwners(OWNER, rows.stream().map(SizeRangeDao::getId).toList());
        return rows.stream().map(r -> toResponse(r, comments.get(r.getId()))).toList();
    }

    public SizeRangeResponse create(SizeRangeRequest request) {
        if (request.name() == null || request.name().isBlank()) throw new BadRequestException("sizeRangeNameRequired");
        SizeRangeDao dao = SizeRangeDao.builder()
                .name(request.name().trim())
                .selection(emptySelection())
                .position(repository.maxPosition() + 1)
                .build();
        apply(dao, request);
        requireUnique(dao.getName(), new UUID(0, 0));
        return toResponse(repository.saveAndFlush(dao), null);
    }

    public SizeRangeResponse update(UUID id, SizeRangeRequest request) {
        SizeRangeDao dao = find(id);
        apply(dao, request);
        requireUnique(dao.getName(), id);
        return toResponse(repository.saveAndFlush(dao), cellCommentService.forOwners(OWNER, List.of(id)).get(id));
    }

    public SizeRangeResponse duplicate(UUID id) {
        SizeRangeDao src = find(id);
        SizeRangeDao copy = SizeRangeDao.builder()
                .name(SizeLibraryRows.copyName(src.getName(), repository.findAllNames(), 200))
                .imageKey(src.getImageKey())
                .defaultSize(src.getDefaultSize())
                .grading(src.isGrading())
                .dimensional(src.getDimensional())
                .selection(new LinkedHashMap<>(src.getSelection()))
                .enabledCells(new ArrayList<>(src.getEnabledCells()))
                .approvedSizes(new ArrayList<>(src.getApprovedSizes()))
                .approvedAt(src.getApprovedAt())
                .rows(new ArrayList<>(src.getRows()))
                .position(repository.maxPosition() + 1)
                .build();
        return toResponse(repository.saveAndFlush(copy), null);
    }

    public void delete(UUID id) {
        SizeRangeDao dao = find(id);
        if (templateRepository.existsBySizeRangeId(id)) throw new ConflictException("sizeRangeInUse", new Object[]{dao.getName()});
        repository.delete(dao);
        cellCommentService.deleteForOwners(OWNER, List.of(id));
        attachmentService.deleteForOwners(OWNER, List.of(id));
    }

    public List<SizeRangeResponse> reorder(List<UUID> ids) {
        List<SizeRangeDao> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Positions.apply(rows, ids, SizeRangeDao::getId, SizeRangeDao::setPosition, "invalidSizeLibraryOrder");
        repository.saveAllAndFlush(rows);
        return list();
    }


    private void apply(SizeRangeDao dao, SizeRangeRequest r) {
        if (r.name() != null) {
            if (r.name().isBlank()) throw new BadRequestException("sizeRangeNameRequired");
            dao.setName(r.name().trim());
        }
        String image = plmImageService.toKey(r.image());
        if (image != null) dao.setImageKey(emptyToNull(image));
        if (r.defaultSize() != null) dao.setDefaultSize(r.defaultSize().trim());
        if (r.grading() != null) dao.setGrading(r.grading());
        if (r.dimensional() != null) dao.setDimensional(r.dimensional() == 0 ? null : r.dimensional().shortValue());
        if (r.selection() != null) {
            Map<String, List<String>> selection = emptySelection();
            r.selection().forEach((k, v) -> selection.put(k, v == null ? List.of() : List.copyOf(new LinkedHashSet<>(v))));
            dao.setSelection(selection);
        }
        if (r.enabledCells() != null) dao.setEnabledCells(new ArrayList<>(new LinkedHashSet<>(r.enabledCells())));
        if (r.approvedSizes() != null) {
            dao.setApprovedSizes(new ArrayList<>(r.approvedSizes()));
            // The server owns the approval time.
            dao.setApprovedAt(r.approvedSizes().isEmpty() ? null : Instant.now());
        }
        if (r.rows() != null) dao.setRows(SizeLibraryRows.grading(r.rows()));
    }

    private static Map<String, List<String>> emptySelection() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("Size", List.of());
        m.put("Length", List.of());
        return m;
    }

    private SizeRangeDao find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("sizeRangeNotFound", id));
    }

    private void requireUnique(String name, UUID selfId) {
        if (repository.existsByNameIgnoreCaseAndIdNot(name, selfId)) {
            throw new ConflictException("sizeRangeAlreadyExists", new Object[]{name});
        }
    }

    private SizeRangeResponse toResponse(SizeRangeDao d, Map<String, CellComment> comments) {
        return new SizeRangeResponse(d.getId(), d.getName(), plmImageService.url(d.getImageKey()), d.getDefaultSize(),
                d.isGrading(), d.getDimensional() == null ? null : d.getDimensional().intValue(), d.getSelection(),
                d.getEnabledCells(), d.getApprovedSizes(), d.getApprovedAt(), d.getRows(), d.getPosition(),
                comments == null ? Map.of() : comments, d.getCreatedAt());
    }
}
