package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.http.dtos.requests.StyleRequest;
import com.familiemunshi.http.dtos.requests.StyleSectionRequest;
import com.familiemunshi.http.dtos.responses.StyleResponses.*;
import com.familiemunshi.jpa.daos.StyleDao;
import com.familiemunshi.jpa.daos.StyleSectionDao;
import com.familiemunshi.jpa.repositories.StyleRepository;
import com.familiemunshi.jpa.repositories.StyleSectionRepository;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Styles (articles) and their workspace sections. A section is one JSON
 * document per style (array of rows, or an object such as the sales
 * contract), replaced whole and guarded by an optimistic version so two
 * people editing the same section do not silently overwrite each other.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class StyleService {

    public static final Set<String> SECTIONS = Set.of("samples", "reviews", "quotes", "pos", "supplierRequests",
            "salesContract", "inspections", "issues", "imageSheets", "boms", "specSheets", "documents", "styleSkus",
            "sizeCharts", "colorwayComments", "colorwayOrder", "canvases");

    /** Serialized size limit of one section / of the properties document. */
    static final int MAX_SECTION_CHARS = 4_000_000;
    static final int MAX_PROPERTIES_CHARS = 1_000_000;
    private static final Pattern PROPERTY_KEY = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,59}$");

    private final StyleRepository styles;
    private final StyleSectionRepository sections;
    private final PlmImageService images;
    private final CellCommentService cellComments;
    private final AttachmentService attachments;
    private final ObjectMapper objectMapper;
    private final com.familiemunshi.jpa.repositories.BoxItemRepository boxItems;

    // ------------------------------------------------------------------ styles

    @Transactional(readOnly = true)
    public List<StyleResponse> list() {
        return styles.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public StyleResponse get(String code) {
        return toResponse(find(code));
    }

    public StyleResponse create(StyleRequest r, UUID actorId) {
        String code = r.code() == null ? nextFreeNumber() : r.code().trim();
        if (styles.existsByStyleNumber(code)) throw new ConflictException("styleNumberTaken", new Object[]{code});
        StyleDao dao = StyleDao.builder().id(UUID.randomUUID()).styleNumber(code).createdBy(actorId).build();
        apply(dao, r);
        return toResponse(styles.saveAndFlush(dao));
    }

    public StyleResponse update(String code, StyleRequest r) {
        if (r.code() != null && !r.code().equals(code)) throw new BadRequestException("invalidStyleProperty", "code");
        StyleDao dao = find(code);
        apply(dao, r);
        return toResponse(styles.saveAndFlush(dao));
    }

    public void delete(String code) {
        StyleDao dao = find(code);
        long pieces = boxItems.piecesOf(dao.getStyleNumber());
        if (pieces > 0) throw new ConflictException("styleHasStock", new Object[]{code, pieces});
        cellComments.deleteForOwners(CellCommentOwnerType.STYLE, List.of(dao.getId()));
        attachments.deleteForOwners(CellCommentOwnerType.STYLE, List.of(dao.getId()));
        styles.delete(dao);
    }

    // ---------------------------------------------------------------- sections

    @Transactional(readOnly = true)
    public WorkspaceResponse workspace(String code) {
        StyleDao style = find(code);
        Map<String, SectionResponse> out = new LinkedHashMap<>();
        sections.findAllByStyleId(style.getId()).forEach(s -> out.put(s.getSection(), toResponse(s)));
        return new WorkspaceResponse(style.getStyleNumber(), out);
    }

    /** Workspaces of several styles at once (unknown style numbers are skipped). */
    @Transactional(readOnly = true)
    public List<WorkspaceResponse> workspaces(Collection<String> codes) {
        if (codes == null || codes.isEmpty()) return List.of();
        List<StyleDao> found = styles.findAllByStyleNumberIn(codes);
        Map<UUID, Map<String, SectionResponse>> byStyle = new HashMap<>();
        sections.findAllByStyleIdIn(found.stream().map(StyleDao::getId).toList()).forEach(s ->
                byStyle.computeIfAbsent(s.getStyleId(), k -> new LinkedHashMap<>()).put(s.getSection(), toResponse(s)));
        return found.stream()
                .map(st -> new WorkspaceResponse(st.getStyleNumber(), byStyle.getOrDefault(st.getId(), Map.of())))
                .toList();
    }

    public SectionResponse saveSection(String code, String section, StyleSectionRequest r, UUID actorId) {
        requireSection(section);
        StyleDao style = find(code);
        Object data = images.encodeTree(r.data());
        if (!(data instanceof List<?>) && !(data instanceof Map<?, ?>)) {
            throw new BadRequestException("invalidStyleSection", section);
        }
        int size = objectMapper.writeValueAsString(data).length();
        if (size > MAX_SECTION_CHARS) {
            throw new BadRequestException("styleSectionTooLarge", section, size, MAX_SECTION_CHARS);
        }
        StyleSectionDao dao = sections.findByStyleIdAndSection(style.getId(), section)
                .orElseGet(() -> StyleSectionDao.builder().id(UUID.randomUUID()).styleId(style.getId())
                        .section(section).version(0).build());
        if (dao.getVersion() != r.version()) {
            throw new ConflictException("styleSectionConflict", new Object[]{section, code});
        }
        dao.setData(data);
        dao.setVersion(dao.getVersion() + 1);
        dao.setUpdatedBy(actorId);
        return toResponse(sections.saveAndFlush(dao));
    }

    /**
     * Server-side change of one section (orders → POs): locks the row, applies
     * `change` to the stored document and bumps the version, so open editors
     * get a 409 and reload. Unknown styles are skipped (returns false).
     */
    public boolean mutateSection(String code, String section, java.util.function.UnaryOperator<Object> change) {
        requireSection(section);
        Optional<StyleDao> style = styles.findByStyleNumber(code);
        if (style.isEmpty()) return false;
        UUID styleId = style.get().getId();
        StyleSectionDao dao = sections.lockSection(styleId, section).orElseGet(() -> StyleSectionDao.builder()
                .id(UUID.randomUUID()).styleId(styleId).section(section).version(0).data(new ArrayList<>()).build());
        Object next = change.apply(dao.getData());
        if (next == dao.getData()) return true;
        dao.setData(next);
        dao.setVersion(dao.getVersion() + 1);
        sections.saveAndFlush(dao);
        return true;
    }

    /** One section of the given styles (every style that has it when `codes` is empty). */
    @Transactional(readOnly = true)
    public List<StyleSectionResponse> sectionOf(String section, Collection<String> codes) {
        requireSection(section);
        Map<UUID, String> numbers = new HashMap<>();
        List<StyleSectionDao> rows;
        if (codes == null || codes.isEmpty()) {
            styles.findAll().forEach(s -> numbers.put(s.getId(), s.getStyleNumber()));
            rows = sections.findAllBySection(section);
        } else {
            styles.findAllByStyleNumberIn(codes).forEach(s -> numbers.put(s.getId(), s.getStyleNumber()));
            rows = sections.findAllBySectionAndStyleIdIn(section, numbers.keySet());
        }
        return rows.stream()
                .map(s -> new StyleSectionResponse(numbers.get(s.getStyleId()), section,
                        images.decodeTree(s.getData()), s.getVersion()))
                .toList();
    }

    /** SKU by Variant # Production, Variant # Sample or Style SKU, in any style. */
    @Transactional(readOnly = true)
    public Optional<SkuLookupResponse> findSku(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        return sections.findSku(code.trim()).stream().findFirst().flatMap(row -> {
            UUID styleId = UUID.fromString((String) row[0]);
            Object sku = objectMapper.readValue((String) row[1], Object.class);
            return styles.findById(styleId)
                    .map(s -> new SkuLookupResponse(s.getStyleNumber(), images.decodeTree(sku)));
        });
    }

    /** A style document (Style → Documents) by its id, in any style. */
    @Transactional(readOnly = true)
    public Optional<StyleDocumentResponse> findDocument(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        return sections.findDocument(id.trim()).stream().findFirst().flatMap(row -> {
            Object doc = objectMapper.readValue((String) row[1], Object.class);
            return styles.findById(UUID.fromString((String) row[0]))
                    .map(s -> new StyleDocumentResponse(s.getStyleNumber(), images.decodeTree(doc)));
        });
    }

    // ----------------------------------------------------------------- helpers

    private StyleDao find(String code) {
        return styles.findByStyleNumber(code).orElseThrow(() -> new ResourceNotFoundException("styleNotFound", code));
    }

    private static void requireSection(String section) {
        if (!SECTIONS.contains(section)) throw new BadRequestException("invalidStyleSection", section);
    }

    /** Next free 6-digit number (skips numbers taken by hand-entered codes). */
    private String nextFreeNumber() {
        String code;
        do {
            code = String.valueOf(styles.nextNumber());
        } while (styles.existsByStyleNumber(code));
        return code;
    }

    private void apply(StyleDao d, StyleRequest r) {
        set(r.styleType(), d::setStyleType);
        set(r.sizeChartTemplate(), d::setSizeChartTemplate);
        set(r.deliveryMonth(), d::setDeliveryMonth);
        set(r.collectionType(), d::setCollectionType);
        set(r.seasonId(), d::setSeasonId);
        set(r.departmentId(), d::setDepartmentId);
        set(r.categoryId(), d::setCategoryId);
        set(r.categoryName(), d::setCategoryName);
        set(r.supplierId(), d::setSupplierId);
        set(r.assignedBranchId(), d::setAssignedBranchId);
        set(r.assignedBranchName(), d::setAssignedBranchName);
        set(r.copiedFrom(), d::setCopiedFrom);
        set(r.promoteStatus(), d::setPromoteStatus);
        if (r.carryOver() != null) d.setCarryOver(r.carryOver());
        if (r.autoProtoSr() != null) d.setAutoProtoSr(r.autoProtoSr());
        if (r.autoSmsSr() != null) d.setAutoSmsSr(r.autoSmsSr());
        if (r.autoFfpSr() != null) d.setAutoFfpSr(r.autoFfpSr());
        if (r.classification() != null) d.setClassification(new ArrayList<>(r.classification()));
        if (r.properties() != null) d.setProperties(mergeProperties(d.getProperties(), r.properties()));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mergeProperties(Map<String, Object> current, Map<String, Object> patch) {
        Map<String, Object> merged = new LinkedHashMap<>(current == null ? Map.of() : current);
        patch.forEach((key, value) -> {
            if (!PROPERTY_KEY.matcher(key).matches()) throw new BadRequestException("invalidStyleProperty", key);
            if (value == null) merged.remove(key);
            else merged.put(key, images.encodeTree(value));
        });
        int size = objectMapper.writeValueAsString(merged).length();
        if (size > MAX_PROPERTIES_CHARS) {
            throw new BadRequestException("styleSectionTooLarge", "properties", size, MAX_PROPERTIES_CHARS);
        }
        return merged;
    }

    private static void set(String value, Consumer<String> setter) {
        if (value != null) setter.accept(value.trim());
    }

    @SuppressWarnings("unchecked")
    private StyleResponse toResponse(StyleDao d) {
        return new StyleResponse(d.getId(), d.getStyleNumber(), d.getStyleType(), d.getSizeChartTemplate(),
                d.getDeliveryMonth(), d.getCollectionType(), d.getSeasonId(), d.getDepartmentId(), d.getCategoryId(),
                d.getCategoryName(), d.getSupplierId(), d.getAssignedBranchId(), d.getAssignedBranchName(),
                d.isCarryOver(), d.isAutoProtoSr(), d.isAutoSmsSr(), d.isAutoFfpSr(), d.getClassification(),
                d.getCopiedFrom(), d.getPromoteStatus(), (Map<String, Object>) images.decodeTree(d.getProperties()),
                d.getCreatedAt(), d.getUpdatedAt());
    }

    private SectionResponse toResponse(StyleSectionDao s) {
        return new SectionResponse(s.getSection(), images.decodeTree(s.getData()), s.getVersion(), s.getUpdatedAt());
    }
}
