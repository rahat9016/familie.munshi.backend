package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.utils.Positions;
import com.familiemunshi.http.dtos.requests.SizeChartTemplateRequest;
import com.familiemunshi.http.dtos.responses.AttachmentResponse;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.MeasurementRowResponse;
import com.familiemunshi.http.dtos.responses.SizeLibraryResponses.SizeChartTemplateResponse;
import com.familiemunshi.jpa.daos.AttachmentDao;
import com.familiemunshi.jpa.daos.SizeChartTemplateDao;
import com.familiemunshi.jpa.repositories.SizeChartTemplateRepository;
import com.familiemunshi.jpa.repositories.SizeRangeRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.familiemunshi.service.PomService.emptyToNull;

/**
 * Size library → Size chart templates: header info, measurement chart rows
 * (jsonb, saved whole), documents (generic attachments) and comments — row
 * comments in the list grid, measurement-cell comments keyed by row id.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SizeChartTemplateService {

    private static final CellCommentOwnerType OWNER = CellCommentOwnerType.SIZE_CHART_TEMPLATE;

    private final SizeChartTemplateRepository repository;
    private final SizeRangeRepository sizeRangeRepository;
    private final CellCommentService cellCommentService;
    private final AttachmentService attachmentService;
    private final PlmImageService plmImageService;

    @Transactional(readOnly = true)
    public List<SizeChartTemplateResponse> list() {
        return toResponses(repository.findAllByOrderByPositionAscCreatedAtAsc());
    }

    @Transactional(readOnly = true)
    public SizeChartTemplateResponse get(UUID id) {
        return toResponses(List.of(find(id))).getFirst();
    }

    public SizeChartTemplateResponse create(SizeChartTemplateRequest request) {
        if (request.name() == null || request.name().isBlank() || request.sizeRangeId() == null) {
            throw new BadRequestException("templateNameAndRangeRequired");
        }
        SizeChartTemplateDao dao = SizeChartTemplateDao.builder()
                .name(request.name().trim())
                .sizeRangeId(request.sizeRangeId())
                .position(repository.maxPosition() + 1)
                .build();
        apply(dao, request);
        requireUnique(dao.getName(), new UUID(0, 0));
        return toResponses(List.of(repository.saveAndFlush(dao))).getFirst();
    }

    public SizeChartTemplateResponse update(UUID id, SizeChartTemplateRequest request) {
        SizeChartTemplateDao dao = find(id);
        apply(dao, request);
        requireUnique(dao.getName(), id);
        SizeChartTemplateDao saved = repository.saveAndFlush(dao);
        if (request.rows() != null) cellCommentService.pruneSubRows(OWNER, id, SizeLibraryRows.rowIds(saved.getRows()));
        return toResponses(List.of(saved)).getFirst();
    }

    /** Copy as Draft, without documents or comments. */
    public SizeChartTemplateResponse duplicate(UUID id) {
        SizeChartTemplateDao src = find(id);
        SizeChartTemplateDao copy = SizeChartTemplateDao.builder()
                .name(SizeLibraryRows.copyName(src.getName(), repository.findAllNames(), 200))
                .category(src.getCategory()).fit(src.getFit()).division(src.getDivision())
                .imageKey(src.getImageKey()).additionalImageKey(src.getAdditionalImageKey())
                .gprDescription(src.getGprDescription()).gprHistory(src.getGprHistory())
                .sizeRangeId(src.getSizeRangeId()).status("Draft").unit(src.getUnit())
                .info(new LinkedHashMap<>(src.getInfo()))
                .rows(new ArrayList<>(src.getRows()))
                .position(repository.maxPosition() + 1)
                .build();
        return toResponses(List.of(repository.saveAndFlush(copy))).getFirst();
    }

    public void delete(UUID id) {
        repository.delete(find(id));
        cellCommentService.deleteForOwners(OWNER, List.of(id));
        attachmentService.deleteForOwners(OWNER, List.of(id));
    }

    public List<SizeChartTemplateResponse> reorder(List<UUID> ids) {
        List<SizeChartTemplateDao> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Positions.apply(rows, ids, SizeChartTemplateDao::getId, SizeChartTemplateDao::setPosition, "invalidSizeLibraryOrder");
        repository.saveAllAndFlush(rows);
        return list();
    }


    private void apply(SizeChartTemplateDao dao, SizeChartTemplateRequest r) {
        if (r.name() != null) {
            if (r.name().isBlank()) throw new BadRequestException("templateNameAndRangeRequired");
            dao.setName(r.name().trim());
        }
        if (r.category() != null) dao.setCategory(r.category().trim());
        if (r.fit() != null) dao.setFit(r.fit().trim());
        if (r.division() != null) dao.setDivision(r.division().trim());
        String image = plmImageService.toKey(r.image());
        if (image != null) dao.setImageKey(emptyToNull(image));
        String additional = plmImageService.toKey(r.additionalImage());
        if (additional != null) dao.setAdditionalImageKey(emptyToNull(additional));
        if (r.gprDescription() != null) dao.setGprDescription(r.gprDescription());
        if (r.gprHistory() != null) dao.setGprHistory(r.gprHistory());
        if (r.sizeRangeId() != null) {
            if (!sizeRangeRepository.existsById(r.sizeRangeId())) {
                throw new ResourceNotFoundException("sizeRangeNotFound", r.sizeRangeId());
            }
            dao.setSizeRangeId(r.sizeRangeId());
        }
        if (r.status() != null) dao.setStatus(r.status());
        if (r.unit() != null) dao.setUnit(r.unit());
        if (r.info() != null) dao.setInfo(new LinkedHashMap<>(r.info()));
        if (r.rows() != null) dao.setRows(SizeLibraryRows.measurement(r.rows()));
    }

    private SizeChartTemplateDao find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("templateNotFound", id));
    }

    private void requireUnique(String name, UUID selfId) {
        if (repository.existsByNameIgnoreCaseAndIdNot(name, selfId)) {
            throw new ConflictException("templateAlreadyExists", new Object[]{name});
        }
    }

    private List<SizeChartTemplateResponse> toResponses(List<SizeChartTemplateDao> rows) {
        List<UUID> ids = rows.stream().map(SizeChartTemplateDao::getId).toList();
        Map<UUID, Map<String, CellComment>> rowComments = cellCommentService.forOwners(OWNER, ids);
        Map<UUID, Map<String, Map<String, CellComment>>> cellComments = cellCommentService.nestedForOwners(OWNER, ids);
        Map<UUID, List<AttachmentDao>> documents = attachmentService.forOwners(OWNER, ids);
        return rows.stream().map(d -> {
            Map<String, Map<String, CellComment>> byRow = cellComments.getOrDefault(d.getId(), Map.of());
            return new SizeChartTemplateResponse(d.getId(), d.getName(), d.getCategory(), d.getFit(), d.getDivision(),
                    plmImageService.url(d.getImageKey()), plmImageService.url(d.getAdditionalImageKey()),
                    d.getGprDescription(), d.getGprHistory(), d.getSizeRangeId(), d.getStatus(), d.getUnit(), d.getInfo(),
                    d.getRows().stream().map(r -> MeasurementRowResponse.of(r, byRow.get(r.id()))).toList(),
                    documents.getOrDefault(d.getId(), List.of()).stream().map(AttachmentResponse::of).toList(),
                    d.getPosition(), rowComments.getOrDefault(d.getId(), Map.of()), d.getCreatedAt());
        }).toList();
    }
}
