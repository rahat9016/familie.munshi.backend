package com.familiemunshi.service.support;

import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.utils.Positions;
import com.familiemunshi.service.AttachmentService;
import com.familiemunshi.service.CellCommentService;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shared behaviour of the small PLM libraries shown as one ordered grid:
 * list (with row comments), create (appended), partial update, delete
 * (comments + attachments cleaned up), reorder.
 *
 * @param <D>   DAO
 * @param <REQ> create / partial-update request
 * @param <RES> response row
 */
@Transactional
public abstract class PlmListService<D extends PlmListRow, REQ, RES> {

    protected final PlmListRepository<D> repository;
    protected final CellCommentService cellCommentService;
    protected final AttachmentService attachmentService;
    private final CellCommentOwnerType ownerType;
    private final String notFoundKey;

    protected PlmListService(PlmListRepository<D> repository, CellCommentService cellCommentService,
                             AttachmentService attachmentService, CellCommentOwnerType ownerType, String notFoundKey) {
        this.repository = repository;
        this.cellCommentService = cellCommentService;
        this.attachmentService = attachmentService;
        this.ownerType = ownerType;
        this.notFoundKey = notFoundKey;
    }

    /** New DAO from a create request (required fields checked here). */
    protected abstract D newRow(REQ request);

    /** Applies the non-null fields of a partial update. */
    protected abstract void apply(D row, REQ request);

    /** Uniqueness and cross-field checks; `selfId` is null on create. */
    protected abstract void validate(D row, UUID selfId);

    protected abstract RES toResponse(D row, Map<String, CellComment> comments);

    /** Hook before a row is deleted (e.g. "in use" checks). */
    protected void beforeDelete(D row) {
    }

    @Transactional(readOnly = true)
    public List<RES> list() {
        return respond(repository.findAllByOrderByPositionAscCreatedAtAsc());
    }

    public RES create(REQ request) {
        D row = newRow(request);
        row.setPosition(repository.maxPosition() + 1);
        validate(row, null);
        return respond(List.of(repository.saveAndFlush(row))).getFirst();
    }

    public RES update(UUID id, REQ request) {
        D row = find(id);
        apply(row, request);
        validate(row, id);
        return respond(List.of(repository.saveAndFlush(row))).getFirst();
    }

    public void delete(UUID id) {
        D row = find(id);
        beforeDelete(row);
        repository.delete(row);
        cellCommentService.deleteForOwners(ownerType, List.of(id));
        attachmentService.deleteForOwners(ownerType, List.of(id));
    }

    public List<RES> reorder(List<UUID> ids) {
        List<D> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Positions.apply(rows, ids, PlmListRow::getId, PlmListRow::setPosition, "invalidListOrder");
        repository.saveAllAndFlush(rows);
        return list();
    }

    protected D find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException(notFoundKey, id));
    }

    protected List<RES> respond(List<D> rows) {
        Map<UUID, Map<String, CellComment>> comments =
                cellCommentService.forOwners(ownerType, rows.stream().map(PlmListRow::getId).toList());
        return rows.stream().map(r -> toResponse(r, comments.getOrDefault(r.getId(), Map.of()))).toList();
    }
}
