package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.utils.Positions;
import com.familiemunshi.http.dtos.requests.MaterialRequest;
import com.familiemunshi.jpa.daos.AttachmentDao;
import com.familiemunshi.jpa.daos.MaterialDao;
import com.familiemunshi.jpa.repositories.MaterialRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import com.familiemunshi.service.support.JsonRows;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Material library. Core columns drive filtering and grouping; the detail
 * page's long tail of text/flag fields lives in `details` (jsonb) and is
 * returned flattened, so the response matches the admin panel's IMaterial.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class MaterialService {

    private static final CellCommentOwnerType OWNER = CellCommentOwnerType.MATERIAL;

    /** Keys that are columns, system fields or nested lists — never accepted inside `details`. */
    private static final Set<String> RESERVED = Set.of("id", "code", "material", "materialType", "materialClass",
            "materialSubClass", "approvalState", "isActive", "isSustainable", "image", "images", "documents",
            "coloredMaterials", "materialSizes", "cellComments", "createdAt", "createdBy", "modifiedAt", "modifiedBy",
            "position", "actions");

    private final MaterialRepository repository;
    private final CellCommentService cellCommentService;
    private final AttachmentService attachmentService;
    private final PlmImageService plmImageService;
    private final UserDisplayNameService userDisplayNameService;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        return respond(repository.findAllByOrderByPositionAscCreatedAtAsc());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> get(UUID id) {
        return respond(List.of(find(id))).getFirst();
    }

    public Map<String, Object> create(MaterialRequest r, UUID actorId) {
        if (blank(r.material()) || blank(r.materialType())) throw new BadRequestException("materialFieldsRequired");
        String actor = userDisplayNameService.nameOf(actorId);
        String prefix = r.codePrefix() == null ? "XX-XX" : r.codePrefix();
        MaterialDao row = MaterialDao.builder()
                .code(prefix + "-" + repository.nextCode())
                .material(r.material().trim())
                .materialType(r.materialType().trim())
                .createdBy(actor)
                .modifiedBy(actor)
                .position(repository.maxPosition() + 1)
                .build();
        apply(row, r);
        return respond(List.of(repository.saveAndFlush(row))).getFirst();
    }

    public Map<String, Object> update(UUID id, MaterialRequest r, UUID actorId) {
        MaterialDao row = find(id);
        apply(row, r);
        row.setModifiedBy(userDisplayNameService.nameOf(actorId));
        return respond(List.of(repository.saveAndFlush(row))).getFirst();
    }

    public void delete(UUID id) {
        repository.delete(find(id));
        cellCommentService.deleteForOwners(OWNER, List.of(id));
        attachmentService.deleteForOwners(OWNER, List.of(id));
    }

    public List<Map<String, Object>> reorder(List<UUID> ids) {
        List<MaterialDao> rows = repository.findAllByOrderByPositionAscCreatedAtAsc();
        Positions.apply(rows, ids, MaterialDao::getId, MaterialDao::setPosition, "invalidListOrder");
        repository.saveAllAndFlush(rows);
        return list();
    }

    private void apply(MaterialDao row, MaterialRequest r) {
        if (r.material() != null) {
            if (blank(r.material())) throw new BadRequestException("materialFieldsRequired");
            row.setMaterial(r.material().trim());
        }
        if (r.materialType() != null) {
            if (blank(r.materialType())) throw new BadRequestException("materialFieldsRequired");
            row.setMaterialType(r.materialType().trim());
        }
        if (r.materialClass() != null) row.setMaterialClass(r.materialClass().trim());
        if (r.materialSubClass() != null) row.setMaterialSubClass(r.materialSubClass().trim());
        if (r.approvalState() != null) row.setApprovalState(r.approvalState());
        if (r.isActive() != null) row.setActive(r.isActive());
        if (r.isSustainable() != null) row.setSustainable(r.isSustainable());
        if (r.details() != null) {
            Map<String, Object> merged = new LinkedHashMap<>(row.getDetails());
            merged.putAll(JsonRows.fields(r.details(), 150, 4000, RESERVED, "invalidMaterialField"));
            if (merged.size() > 150) throw new BadRequestException("invalidMaterialField", "too many fields");
            row.setDetails(merged);
        }
        if (r.images() != null) {
            List<String> keys = new ArrayList<>();
            for (String image : r.images()) {
                String key = plmImageService.toKey(image);
                if (key != null && !key.isEmpty() && !keys.contains(key)) keys.add(key);
            }
            row.setImageKeys(keys);
        }
        if (r.coloredMaterials() != null) {
            row.setColoredMaterials(JsonRows.rows(r.coloredMaterials(), 40, 2000, "invalidMaterialField", m -> {
                Object image = m.get("image");
                if (image instanceof String s) {
                    String key = plmImageService.toKey(s);
                    if (key == null || key.isEmpty()) m.remove("image");
                    else m.put("image", key);
                }
                return m;
            }));
        }
        if (r.materialSizes() != null) {
            row.setMaterialSizes(JsonRows.rows(r.materialSizes(), 20, 500, "invalidMaterialField", null));
        }
    }

    private MaterialDao find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("materialNotFound", id));
    }

    private List<Map<String, Object>> respond(List<MaterialDao> rows) {
        List<UUID> ids = rows.stream().map(MaterialDao::getId).toList();
        Map<UUID, Map<String, CellComment>> comments = cellCommentService.forOwners(OWNER, ids);
        Map<UUID, List<AttachmentDao>> documents = attachmentService.forOwners(OWNER, ids);
        return rows.stream().map(d -> toResponse(d, comments.getOrDefault(d.getId(), Map.of()),
                documents.getOrDefault(d.getId(), List.of()))).toList();
    }

    private Map<String, Object> toResponse(MaterialDao d, Map<String, CellComment> comments, List<AttachmentDao> docs) {
        Map<String, Object> out = new LinkedHashMap<>(d.getDetails());
        out.put("id", d.getId());
        out.put("code", d.getCode());
        out.put("material", d.getMaterial());
        out.put("materialType", d.getMaterialType());
        out.put("materialClass", d.getMaterialClass());
        out.put("materialSubClass", d.getMaterialSubClass());
        out.put("approvalState", d.getApprovalState());
        out.put("isActive", d.isActive());
        out.put("isSustainable", d.isSustainable());
        List<Map<String, String>> images = d.getImageKeys().stream()
                .map(k -> Map.of("id", k, "thumbnail", plmImageService.url(k))).toList();
        out.put("images", images);
        out.put("image", images.isEmpty() ? "" : images.getFirst().get("thumbnail"));
        out.put("coloredMaterials", d.getColoredMaterials().stream().map(m -> {
            Map<String, Object> copy = new LinkedHashMap<>(m);
            if (copy.get("image") instanceof String key) copy.put("image", plmImageService.url(key));
            return copy;
        }).toList());
        out.put("materialSizes", d.getMaterialSizes());
        out.put("documents", docs.stream().map(a -> {
            Map<String, Object> doc = new LinkedHashMap<>();
            doc.put("id", a.getId());
            doc.put("name", a.getFileName());
            doc.put("type", a.getContentType());
            doc.put("size", a.getSizeBytes());
            doc.put("addedAt", a.getCreatedAt());
            doc.put("addedBy", a.getAddedBy() == null ? "" : a.getAddedBy());
            return doc;
        }).toList());
        out.put("cellComments", comments);
        out.put("createdAt", d.getCreatedAt());
        out.put("createdBy", d.getCreatedBy());
        out.put("modifiedAt", d.getUpdatedAt());
        out.put("modifiedBy", d.getModifiedBy());
        out.put("position", d.getPosition());
        return out;
    }

    private static boolean blank(String v) {
        return v == null || v.isBlank();
    }
}
