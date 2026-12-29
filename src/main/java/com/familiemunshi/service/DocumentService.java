package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.utils.Positions;
import com.familiemunshi.http.dtos.requests.DocumentRequest;
import com.familiemunshi.jpa.daos.DocumentDao;
import com.familiemunshi.jpa.repositories.DocumentRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Company and personnel documents (metadata; bytes are PLM files keyed by the document id). */
@Service
@Transactional
@RequiredArgsConstructor
public class DocumentService {

    private static final CellCommentOwnerType OWNER = CellCommentOwnerType.DOCUMENT;

    private final DocumentRepository documents;
    private final PlmImageService images;
    private final PlmFileService files;
    private final CellCommentService cellComments;
    private final AttachmentService attachmentService;

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(String section) {
        requireSection(section);
        List<DocumentDao> rows = documents.findAllBySectionOrderByPositionAscCreatedAtAsc(section);
        Map<UUID, Map<String, CellComment>> comments = cellComments.forOwners(OWNER, rows.stream().map(DocumentDao::getId).toList());
        return rows.stream().map(d -> toResponse(d, comments.get(d.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> get(UUID id) {
        DocumentDao d = find(id);
        return toResponse(d, cellComments.forOwners(OWNER, List.of(id)).get(id));
    }

    public Map<String, Object> create(DocumentRequest r) {
        if (r.id() == null || r.section() == null || blank(r.name()) || blank(r.documentType())) {
            throw new BadRequestException("documentFieldsRequired");
        }
        requireSection(r.section());
        requireType(r.section(), r.documentType());
        if (documents.existsById(r.id())) throw new ConflictException("documentExists", new Object[]{r.id()});
        DocumentDao d = DocumentDao.builder().id(r.id()).section(r.section()).name(r.name().trim())
                .documentType(r.documentType()).position(documents.maxPosition(r.section()) + 1).build();
        apply(d, r);
        return toResponse(documents.saveAndFlush(d), null);
    }

    public Map<String, Object> update(UUID id, DocumentRequest r) {
        DocumentDao d = find(id);
        if (r.section() != null && !r.section().equals(d.getSection())) throw new BadRequestException("documentSectionFixed");
        if (r.name() != null) d.setName(r.name().trim());
        if (r.documentType() != null) {
            requireType(d.getSection(), r.documentType());
            d.setDocumentType(r.documentType());
        }
        apply(d, r);
        return get(documents.saveAndFlush(d).getId());
    }

    public void delete(UUID id) {
        DocumentDao d = find(id);
        cellComments.deleteForOwners(OWNER, List.of(id));
        attachmentService.deleteForOwners(OWNER, List.of(id));
        documents.delete(d);
        files.delete("document-file:" + id);
        files.delete("document-image:" + id);
    }

    public List<Map<String, Object>> reorder(String section, List<UUID> ids) {
        requireSection(section);
        List<DocumentDao> rows = documents.findAllBySectionOrderByPositionAscCreatedAtAsc(section);
        Positions.apply(rows, ids, DocumentDao::getId, DocumentDao::setPosition, "invalidListOrder");
        documents.saveAllAndFlush(rows);
        return list(section);
    }

    private void apply(DocumentDao d, DocumentRequest r) {
        if (r.description() != null) d.setDescription(r.description().trim());
        if (r.personName() != null) d.setPersonName(r.personName().trim());
        if (r.certificateNo() != null) {
            String no = r.certificateNo().trim();
            if (!no.isEmpty() && documents.existsByCertificateNoAndIdNot(no, d.getId())) {
                throw new ConflictException("certificateNoTaken", new Object[]{no});
            }
            d.setCertificateNo(no);
        }
        if (Boolean.TRUE.equals(r.clearFile())) d.setFile(null);
        else if (r.file() != null) {
            Object name = r.file().get("name"), type = r.file().get("type"), size = r.file().get("size");
            if (!(name instanceof String) || !(type instanceof String) || !(size instanceof Number)) {
                throw new BadRequestException("invalidDocumentFile");
            }
            d.setFile(new LinkedHashMap<>(Map.of("name", name, "type", type, "size", ((Number) size).longValue())));
        }
        if (r.image() != null) d.setImageKey(images.toKey(r.image()));
    }

    private DocumentDao find(UUID id) {
        return documents.findById(id).orElseThrow(() -> new ResourceNotFoundException("documentNotFound", id));
    }

    private static final Map<String, Set<String>> TYPES = Map.of(
            "company", Set.of("General Training", "Training for Supplier", "Training for Branch", "General", "Company Certificate"),
            "personnel", Set.of("Training Certificate", "Certificate of Completion", "Certificate of Achievement",
                    "Certificate of Appreciation", "Personal Document"));

    private static void requireType(String section, String type) {
        if (!TYPES.get(section).contains(type)) throw new BadRequestException("invalidDocumentType", type);
    }

    private static void requireSection(String section) {
        if (!"company".equals(section) && !"personnel".equals(section)) throw new BadRequestException("invalidDocumentSection", section);
    }

    private static boolean blank(String v) {
        return v == null || v.isBlank();
    }

    private Map<String, Object> toResponse(DocumentDao d, Map<String, CellComment> comments) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("section", d.getSection());
        m.put("name", d.getName());
        m.put("description", d.getDescription());
        m.put("documentType", d.getDocumentType());
        if ("personnel".equals(d.getSection())) {
            m.put("personName", d.getPersonName());
            if (!d.getCertificateNo().isEmpty()) m.put("certificateNo", d.getCertificateNo());
        }
        if (d.getFile() != null) m.put("file", d.getFile());
        m.put("image", images.url(d.getImageKey()));
        m.put("createdAt", d.getCreatedAt());
        m.put("modifiedAt", d.getUpdatedAt());
        m.put("cellComments", comments == null ? Map.of() : comments);
        return m;
    }
}
