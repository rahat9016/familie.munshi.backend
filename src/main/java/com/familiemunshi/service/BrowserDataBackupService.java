package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Backups of module data that earlier app versions saved only in one
 * browser. Kept as uploaded (JSON text) so it can be looked at or restored.
 */
@Service
@RequiredArgsConstructor
public class BrowserDataBackupService {

    /** Browser storage key → module, as the old versions named them. */
    public static final Map<String, String> KEYS = Map.of(
            "styleWorkspace.v1", "styles",
            "documents.v1", "documents",
            "suppliers.v2", "suppliers",
            "careLabels.v1", "care-labels",
            "developmentPlaybook.v1", "playbook",
            "sizeChart.v1", "size-chart",
            "materials", "materials",
            "material-classes.v2", "material-classes",
            "material-sub-classes.v2", "material-sub-classes");

    public record Backup(UUID id, String module, String storageKey, String filename, long sizeBytes,
                         String uploadedBy, Instant createdAt) {
    }

    public record Content(String filename, InputStream content) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final FileStorageService storage;

    @org.springframework.transaction.annotation.Transactional
    public Backup upload(String storageKey, MultipartFile file, UUID actor) {
        String module = KEYS.get(storageKey);
        if (module == null) throw new BadRequestException("invalidBackupKey", storageKey);
        if (file == null || file.isEmpty()) throw new BadRequestException("backupFileRequired");
        String key = storage.uploadFile(file);
        UUID id = UUID.randomUUID();
        String filename = storageKey + "-" + Instant.now().toString().substring(0, 10) + ".json";
        jdbc.update("""
                INSERT INTO browser_data_backups (id, module, storage_key, filename, size_bytes, uploaded_by)
                VALUES (:id, :module, :skey, :filename, :size, :by)
                """, new MapSqlParameterSource().addValue("id", id).addValue("module", module).addValue("skey", storageKey)
                .addValue("filename", filename).addValue("size", file.getSize()).addValue("by", actor));
        // The private object key is only needed for download; keep it next to the row.
        jdbc.update("INSERT INTO browser_data_backup_files (backup_id, object_key) VALUES (:id, :k)",
                new MapSqlParameterSource("id", id).addValue("k", key));
        return list().stream().filter(b -> b.id().equals(id)).findFirst().orElseThrow();
    }

    public List<Backup> list() {
        return jdbc.query("""
                SELECT b.*, COALESCE(trim(u.first_name || ' ' || u.last_name), '') AS by_name
                FROM browser_data_backups b LEFT JOIN users u ON u.id = b.uploaded_by
                ORDER BY b.created_at DESC LIMIT 500
                """, new MapSqlParameterSource(), (rs, i) -> new Backup(rs.getObject("id", UUID.class), rs.getString("module"),
                rs.getString("storage_key"), rs.getString("filename"), rs.getLong("size_bytes"), rs.getString("by_name"),
                rs.getTimestamp("created_at").toInstant()));
    }

    public Content content(UUID id) {
        Map<String, Object> row = jdbc.queryForList("""
                SELECT b.filename, f.object_key FROM browser_data_backups b
                JOIN browser_data_backup_files f ON f.backup_id = b.id WHERE b.id = :id
                """, new MapSqlParameterSource("id", id)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("backupNotFound", id));
        return new Content((String) row.get("filename"), storage.downloadFile((String) row.get("object_key")));
    }
}
