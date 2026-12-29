package com.familiemunshi.service;

import com.familiemunshi.common.utils.Util;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Records and lists admin write requests. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    public record Entry(long id, UUID actorId, String actorName, String method, String path, String resource,
                        int status, String ip, Instant createdAt) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final UserDisplayNameService userNames;

    /** Never fails the request it describes: errors are only logged. */
    public void record(UUID actor, String method, String path, String resource, int status, String ip) {
        try {
            jdbc.update("""
                    INSERT INTO audit_log (actor_id, actor_name, method, path, resource, status, ip)
                    VALUES (:actor, :name, :method, :path, :resource, :status, :ip)
                    """, new MapSqlParameterSource()
                    .addValue("actor", actor).addValue("name", clip(actor == null ? "" : userNames.nameOf(actor), 300))
                    .addValue("method", method).addValue("path", clip(path, 500)).addValue("resource", clip(resource, 100))
                    .addValue("status", status).addValue("ip", clip(ip, 64)));
        } catch (RuntimeException e) {
            log.warn("Could not write audit log entry for {} {}", method, path, e);
        }
    }

    public Page<Entry> page(int page, int size, String search, String resource, UUID actor, LocalDate from, LocalDate to) {
        return page(page, size, search, resource, actor, from, to, null);
    }

    /**
     * Newest first. With {@code before} (id of the last row the client has) the
     * rows strictly older than that row are returned by keyset on
     * (created_at, id) using idx_audit_log_created, instead of OFFSET, so deep
     * pages cost the same as the first one. {@code total} still counts every
     * row matching the filters.
     */
    public Page<Entry> page(int page, int size, String search, String resource, UUID actor, LocalDate from, LocalDate to,
                            Long before) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (search != null && !search.isBlank()) {
            where.append(" AND (path ILIKE :q ESCAPE '!' OR actor_name ILIKE :q ESCAPE '!')");
            p.addValue("q", Util.toSearchPattern(search));
        }
        if (resource != null && !resource.isBlank()) {
            where.append(" AND resource = :resource");
            p.addValue("resource", resource);
        }
        if (actor != null) {
            where.append(" AND actor_id = :actor");
            p.addValue("actor", actor);
        }
        ZoneId zone = ZoneId.systemDefault();
        if (from != null) {
            where.append(" AND created_at >= :from");
            p.addValue("from", from.atStartOfDay(zone).toOffsetDateTime());
        }
        if (to != null) {
            where.append(" AND created_at < :to");
            p.addValue("to", to.plusDays(1).atStartOfDay(zone).toOffsetDateTime());
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM audit_log" + where, p, Long.class);
        if (before != null) {
            where.append(" AND (created_at, id) < (SELECT c.created_at, c.id FROM audit_log c WHERE c.id = :before)");
            p.addValue("before", before);
        }
        long offset = before != null ? 0 : (long) (page - 1) * size;
        p.addValue("limit", size).addValue("offset", offset);
        List<Entry> rows = jdbc.query("SELECT * FROM audit_log" + where + " ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset",
                p, (rs, i) -> new Entry(rs.getLong("id"), rs.getObject("actor_id", UUID.class), rs.getString("actor_name"),
                        rs.getString("method"), rs.getString("path"), rs.getString("resource"), rs.getInt("status"),
                        rs.getString("ip"), rs.getTimestamp("created_at").toInstant()));
        return new PageImpl<>(rows, PageRequest.of(page - 1, size), total == null ? 0 : total);
    }

    /** Resources seen in the log, for the filter. */
    public List<String> resources() {
        return jdbc.queryForList("SELECT DISTINCT resource FROM audit_log WHERE resource <> '' ORDER BY 1 LIMIT 200",
                new MapSqlParameterSource(), String.class);
    }

    private static String clip(String v, int max) {
        return v == null ? "" : v.length() > max ? v.substring(0, max) : v;
    }
}
