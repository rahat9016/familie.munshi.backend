package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.jpa.daos.CellCommentDao;
import com.familiemunshi.jpa.repositories.CellCommentRepository;
import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Generic grid cell comments. Comments are keyed by owner row, an optional
 * sub-row (rowKey, "" for the row itself) and the grid column.
 */
@Service
@Transactional
public class CellCommentService {

    public static final int MAX_HTML_LENGTH = 20_000;
    private static final Pattern COLOR = Pattern.compile("^(|#[0-9A-Fa-f]{6})$");
    private static final Pattern KEY = Pattern.compile("^[A-Za-z0-9_.:|\\-]{1,100}$");

    private static final PolicyFactory POLICY = Sanitizers.FORMATTING
            .and(Sanitizers.BLOCKS)
            .and(Sanitizers.STYLES)
            .and(Sanitizers.LINKS)
            .and(new HtmlPolicyBuilder().allowElements("span", "mark", "s").allowAttributes("style").onElements("span", "p").toFactory());

    private final CellCommentRepository repository;
    private final Map<CellCommentOwnerType, CellCommentOwnerResolver> resolvers = new EnumMap<>(CellCommentOwnerType.class);

    public CellCommentService(CellCommentRepository repository, List<CellCommentOwnerResolver> resolverBeans) {
        this.repository = repository;
        resolverBeans.forEach(r -> r.ownerTypes().forEach(t -> resolvers.put(t, r)));
    }

    /** Create or replace one comment. Empty text and no color removes it. */
    public Optional<CellComment> upsert(CellCommentOwnerType type, UUID ownerId, String rowKey,
                                        String columnKey, String html, String color) {
        String row = normalizeRowKey(rowKey);
        validateKey(columnKey, "columnKey");
        requireOwner(type, ownerId);

        String cleanColor = color == null ? "" : color.trim().toUpperCase(Locale.ROOT);
        if (!COLOR.matcher(cleanColor).matches()) {
            throw new BadRequestException("invalidCellCommentColor", color);
        }
        String cleanHtml = sanitize(html);
        if (cleanHtml.length() > MAX_HTML_LENGTH) {
            throw new BadRequestException("cellCommentTooLong", MAX_HTML_LENGTH);
        }

        Optional<CellCommentDao> existing =
                repository.findByOwnerTypeAndOwnerIdAndRowKeyAndColumnKey(type, ownerId, row, columnKey);

        if (plainText(cleanHtml).isEmpty() && cleanColor.isEmpty()) {
            existing.ifPresent(repository::delete);
            return Optional.empty();
        }

        CellCommentDao dao = existing.orElseGet(() -> CellCommentDao.builder()
                .ownerType(type).ownerId(ownerId).rowKey(row).columnKey(columnKey).build());
        dao.setHtml(cleanHtml);
        dao.setColor(cleanColor);
        repository.saveAndFlush(dao);
        return Optional.of(new CellComment(cleanHtml, cleanColor));
    }

    public void delete(CellCommentOwnerType type, UUID ownerId, String rowKey, String columnKey) {
        requireOwner(type, ownerId);
        repository.findByOwnerTypeAndOwnerIdAndRowKeyAndColumnKey(type, ownerId, normalizeRowKey(rowKey), columnKey)
                .ifPresent(repository::delete);
    }

    /** Row-level comments (rowKey "") per owner: ownerId → columnKey → comment. */
    @Transactional(readOnly = true)
    public Map<UUID, Map<String, CellComment>> forOwners(CellCommentOwnerType type, Collection<UUID> ownerIds) {
        Map<UUID, Map<String, CellComment>> result = new HashMap<>();
        if (ownerIds.isEmpty()) return result;
        for (CellCommentDao c : repository.findAllByOwnerTypeAndOwnerIdIn(type, ownerIds)) {
            if (!c.getRowKey().isEmpty()) continue;
            result.computeIfAbsent(c.getOwnerId(), k -> new LinkedHashMap<>())
                    .put(c.getColumnKey(), new CellComment(c.getHtml(), c.getColor()));
        }
        return result;
    }

    /** Sub-row comments per owner: ownerId → rowKey → columnKey → comment. */
    @Transactional(readOnly = true)
    public Map<UUID, Map<String, Map<String, CellComment>>> nestedForOwners(CellCommentOwnerType type,
                                                                           Collection<UUID> ownerIds) {
        Map<UUID, Map<String, Map<String, CellComment>>> result = new HashMap<>();
        if (ownerIds.isEmpty()) return result;
        for (CellCommentDao c : repository.findAllByOwnerTypeAndOwnerIdIn(type, ownerIds)) {
            if (c.getRowKey().isEmpty()) continue;
            result.computeIfAbsent(c.getOwnerId(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(c.getRowKey(), k -> new LinkedHashMap<>())
                    .put(c.getColumnKey(), new CellComment(c.getHtml(), c.getColor()));
        }
        return result;
    }

    /** After a nested grid is saved whole: drop comments of sub-rows that no longer exist. */
    public void pruneSubRows(CellCommentOwnerType type, UUID ownerId, Collection<String> keepRowKeys) {
        if (keepRowKeys.isEmpty()) repository.deleteAllSubRows(type, ownerId);
        else repository.deleteSubRowsNotIn(type, ownerId, keepRowKeys);
    }

    /** Owners call this when they delete rows (comments have no FK). */
    public void deleteForOwners(CellCommentOwnerType type, Collection<UUID> ownerIds) {
        if (!ownerIds.isEmpty()) repository.deleteAllByOwner(type, ownerIds);
    }

    static String sanitize(String html) {
        return html == null ? "" : POLICY.sanitize(html).trim();
    }

    static String plainText(String html) {
        return html.replaceAll("<[^>]*>", " ").replace("&nbsp;", " ").replace("&#160;", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private void requireOwner(CellCommentOwnerType type, UUID ownerId) {
        CellCommentOwnerResolver resolver = resolvers.get(type);
        if (resolver == null || ownerId == null || !resolver.exists(type, ownerId)) {
            throw new ResourceNotFoundException("cellCommentOwnerNotFound", type, ownerId);
        }
    }

    private static String normalizeRowKey(String rowKey) {
        if (rowKey == null || rowKey.isBlank()) return "";
        validateKey(rowKey, "rowKey");
        return rowKey;
    }

    private static void validateKey(String key, String name) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new BadRequestException("invalidCellCommentKey", name);
        }
    }
}
