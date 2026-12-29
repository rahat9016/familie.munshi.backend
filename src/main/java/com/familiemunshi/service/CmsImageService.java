package com.familiemunshi.service;

import com.familiemunshi.common.component.StorageFileSupport;
import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.service.FileStorageService;
import com.familiemunshi.common.service.StorageCleanup;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pictures of the website content (careers, hero, banners, media gallery).
 * Clients upload through POST /cms-images and then send the returned URL or
 * key in JSON; only keys this service produced are accepted back.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CmsImageService {

    private static final String PREFIX = "public/" + StorageFileSupport.CMS_IMAGES + "/";
    private static final Pattern KEY = Pattern.compile(
            Pattern.quote(PREFIX) + "[0-9a-fA-F-]{36}\\.(?:jpg|jpeg|png|webp)");

    private final FileStorageService fileStorageService;
    private final NamedParameterJdbcTemplate jdbc;
    private final StorageCleanup cleanup;

    public record Uploaded(String key, String url) {
    }

    public Uploaded upload(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException("cmsImageRequired");
        String key = fileStorageService.uploadPublicFile(file, StorageFileSupport.CMS_IMAGES);
        jdbc.update("INSERT INTO cms_uploads (image_key) VALUES (:k) ON CONFLICT DO NOTHING", new MapSqlParameterSource("k", key));
        return new Uploaded(key, url(key));
    }

    /** Fresh URL for a stored key; "" when none. */
    public String url(String key) {
        if (key == null || key.isBlank()) return "";
        try {
            return fileStorageService.getPublicUrl(key);
        } catch (RuntimeException e) {
            log.warn("Could not build URL for image {}", key, e);
            return "";
        }
    }

    /** null keeps (PATCH), "" clears, otherwise a key or a URL this service produced. */
    public String toKey(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.isEmpty()) return "";
        if (KEY.matcher(v).matches()) return v;
        if (v.startsWith("http://") || v.startsWith("https://")) {
            try {
                String path = URLDecoder.decode(URI.create(v).getRawPath(), StandardCharsets.UTF_8);
                Matcher m = KEY.matcher(path);
                if (m.find()) return m.group();
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        throw new BadRequestException("invalidCmsImage");
    }

    public boolean isKey(String value) {
        return value != null && KEY.matcher(value).matches();
    }

    /**
     * Deletes a stored picture (after commit) once no hero banner, media
     * item, job opening or banner design points at it any more.
     */
    public void releaseIfUnused(String key, String keepKey) {
        if (key == null || key.isBlank() || key.equals(keepKey) || !isKey(key)) return;
        if (refsOf(key) == 0) cleanup.deleteAfterCommit(key);
    }

    /** Rows pointing at the picture (job descriptions may embed its URL). */
    private int refsOf(String key) {
        Integer refs = jdbc.queryForObject("""
                SELECT (SELECT count(*) FROM hero_banners WHERE image_key = :k)
                     + (SELECT count(*) FROM media_items WHERE image_key = :k)
                     + (SELECT count(*) FROM careers WHERE image_key = :k OR strpos(description, :k) > 0)
                     + (SELECT count(*) FROM banner_designs WHERE preview_key = :k
                          OR EXISTS (SELECT 1 FROM jsonb_each_text(data -> 'images') e WHERE e.value = :k))
                """, new MapSqlParameterSource("k", key), Integer.class);
        return refs == null ? 0 : refs;
    }

    /**
     * Nightly: pictures uploaded over a day ago that nothing uses are deleted
     * from storage; used ones stop being tracked here (deleting their owner
     * releases them). Returns how many files were deleted.
     */
    @Scheduled(cron = "${cms.upload-sweep-cron:0 30 3 * * *}")
    public int sweepUnusedUploads() {
        int deleted = 0;
        List<String> keys = jdbc.queryForList("""
                SELECT image_key FROM cms_uploads WHERE uploaded_at < now() - interval '1 day'
                ORDER BY uploaded_at LIMIT 500
                """, new MapSqlParameterSource(), String.class);
        for (String key : keys) {
            if (refsOf(key) == 0) {
                try {
                    fileStorageService.deleteFile(key);
                    deleted++;
                } catch (RuntimeException e) {
                    log.warn("Could not delete unused picture {}", key, e);
                    continue;
                }
            }
            jdbc.update("DELETE FROM cms_uploads WHERE image_key = :k", new MapSqlParameterSource("k", key));
        }
        if (deleted > 0) log.info("Deleted {} unused website picture(s)", deleted);
        return deleted;
    }
}
