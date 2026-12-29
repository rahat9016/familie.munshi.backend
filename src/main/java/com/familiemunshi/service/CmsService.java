package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.service.StorageCleanup;
import com.familiemunshi.service.support.JsonRows;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.*;

/** Website content: Home page hero banners, the media gallery and saved banner/poster designs. */
@Service
@RequiredArgsConstructor
public class CmsService {

    // ── records ─────────────────────────────────────────────────────────

    public record HeroBanner(UUID id, String title, String description, String ctaLabel, String ctaHref, String image,
                             String bgColor, String textColor, boolean isActive, int position, Instant updatedAt) {
    }

    public record HeroInput(String title, String description, String ctaLabel, String ctaHref, String image,
                            String bgColor, String textColor, Boolean isActive) {
    }

    public record MediaItem(UUID id, String name, String category, String url, long sizeBytes, Integer width,
                            Integer height, Instant createdAt) {
    }

    public record BannerDesign(UUID id, String name, String templateId, List<Map<String, Object>> textElements,
                               Map<String, String> images, String preview, Instant createdAt, Instant updatedAt) {
    }

    public record DesignInput(String name, String templateId, List<Map<String, Object>> textElements,
                              Map<String, String> images, String preview) {
    }

    private static final Set<String> MEDIA_CATEGORIES = Set.of("product", "category", "other");
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final CmsImageService images;
    private final StorageCleanup cleanup;
    private final ObjectMapper objectMapper;

    // ── hero banners ────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<HeroBanner> heroBanners(boolean activeOnly) {
        return jdbc.query("SELECT * FROM hero_banners" + (activeOnly ? " WHERE is_active" : "")
                + " ORDER BY position, created_at, id", new MapSqlParameterSource(), (rs, i) -> new HeroBanner(
                rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("description"),
                rs.getString("cta_label"), rs.getString("cta_href"), images.url(rs.getString("image_key")),
                rs.getString("bg_color"), rs.getString("text_color"), rs.getBoolean("is_active"),
                rs.getInt("position"), rs.getTimestamp("updated_at").toInstant()));
    }

    @Transactional
    public HeroBanner createHero(HeroInput in) {
        UUID id = UUID.randomUUID();
        Integer max = jdbc.queryForObject("SELECT COALESCE(MAX(position), -1) FROM hero_banners", new MapSqlParameterSource(), Integer.class);
        jdbc.update("""
                INSERT INTO hero_banners (id, title, description, cta_label, cta_href, image_key, bg_color, text_color, is_active, position)
                VALUES (:id, :title, :description, :cta_label, :cta_href, :image_key, :bg_color, :text_color, :is_active, :position)
                """, new MapSqlParameterSource()
                .addValue("id", id).addValue("title", in.title().trim())
                .addValue("description", trim(in.description())).addValue("cta_label", trim(in.ctaLabel()))
                .addValue("cta_href", href(in.ctaHref())).addValue("image_key", blankToNull(images.toKey(in.image())))
                .addValue("bg_color", trim(in.bgColor())).addValue("text_color", trim(in.textColor()))
                .addValue("is_active", in.isActive() == null || in.isActive())
                .addValue("position", (max == null ? -1 : max) + 1));
        return hero(id);
    }

    @Transactional
    public HeroBanner updateHero(UUID id, HeroInput in) {
        String oldImage = imageOf("hero_banners", id, "heroBannerNotFound");
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        StringBuilder set = new StringBuilder("updated_at = now()");
        if (in.title() != null) set(set, p, "title", in.title().trim());
        if (in.description() != null) set(set, p, "description", in.description().trim());
        if (in.ctaLabel() != null) set(set, p, "cta_label", in.ctaLabel().trim());
        if (in.ctaHref() != null) set(set, p, "cta_href", href(in.ctaHref()));
        if (in.bgColor() != null) set(set, p, "bg_color", in.bgColor().trim());
        if (in.textColor() != null) set(set, p, "text_color", in.textColor().trim());
        if (in.isActive() != null) set(set, p, "is_active", in.isActive());
        String newImage = images.toKey(in.image());
        if (newImage != null) set(set, p, "image_key", blankToNull(newImage));
        jdbc.update("UPDATE hero_banners SET " + set + " WHERE id = :id", p);
        if (newImage != null) releaseIfUnused(oldImage, newImage);
        return hero(id);
    }

    @Transactional
    public void deleteHero(UUID id) {
        String image = imageOf("hero_banners", id, "heroBannerNotFound");
        jdbc.update("DELETE FROM hero_banners WHERE id = :id", new MapSqlParameterSource("id", id));
        releaseIfUnused(image, null);
    }

    @Transactional
    public List<HeroBanner> reorderHero(List<UUID> ids) {
        List<UUID> current = jdbc.queryForList("SELECT id FROM hero_banners", new MapSqlParameterSource(), UUID.class);
        if (ids == null || ids.size() != current.size() || !new HashSet<>(ids).equals(new HashSet<>(current))) {
            throw new BadRequestException("heroBannerOrderMismatch");
        }
        for (int i = 0; i < ids.size(); i++) {
            jdbc.update("UPDATE hero_banners SET position = :p WHERE id = :id",
                    new MapSqlParameterSource().addValue("p", i).addValue("id", ids.get(i)));
        }
        return heroBanners(false);
    }

    private HeroBanner hero(UUID id) {
        return heroBanners(false).stream().filter(h -> h.id().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("heroBannerNotFound", id));
    }

    // ── media gallery ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<MediaItem> media(String category, String search) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (category != null && MEDIA_CATEGORIES.contains(category)) {
            where.append(" AND category = :category");
            p.addValue("category", category);
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND name ILIKE :q ESCAPE '!'");
            p.addValue("q", com.familiemunshi.common.utils.Util.toSearchPattern(search));
        }
        return jdbc.query("SELECT * FROM media_items" + where + " ORDER BY created_at DESC, id LIMIT 1000", p,
                (rs, i) -> new MediaItem(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("category"),
                        images.url(rs.getString("image_key")), rs.getLong("size_bytes"),
                        (Integer) rs.getObject("width"), (Integer) rs.getObject("height"),
                        rs.getTimestamp("created_at").toInstant()));
    }

    @Transactional
    public MediaItem uploadMedia(UUID user, MultipartFile file, String name, String category, Integer width, Integer height) {
        String cat = category == null || category.isBlank() ? "other" : category.trim().toLowerCase(Locale.ROOT);
        if (!MEDIA_CATEGORIES.contains(cat)) throw new BadRequestException("invalidMediaCategory", cat);
        CmsImageService.Uploaded up = images.upload(file);
        String label = name == null || name.isBlank()
                ? Optional.ofNullable(file.getOriginalFilename()).map(f -> f.replaceAll("\\.[^.]+$", "")).orElse("Image")
                : name.trim();
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("""
                    INSERT INTO media_items (id, name, category, image_key, size_bytes, width, height, uploaded_by)
                    VALUES (:id, :name, :category, :key, :size, :width, :height, :user)
                    """, new MapSqlParameterSource()
                    .addValue("id", id).addValue("name", label.length() > 255 ? label.substring(0, 255) : label)
                    .addValue("category", cat).addValue("key", up.key()).addValue("size", file.getSize())
                    .addValue("width", positive(width)).addValue("height", positive(height)).addValue("user", user));
        } catch (RuntimeException e) {
            cleanup.deleteAfterCommit(up.key());
            throw e;
        }
        return media(null, null).stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
    }

    @Transactional
    public MediaItem renameMedia(UUID id, String name, String category) {
        imageOf("media_items", id, "mediaItemNotFound");
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        StringBuilder set = new StringBuilder("id = id");
        if (name != null && !name.isBlank()) set(set, p, "name", name.trim());
        if (category != null) {
            if (!MEDIA_CATEGORIES.contains(category)) throw new BadRequestException("invalidMediaCategory", category);
            set(set, p, "category", category);
        }
        jdbc.update("UPDATE media_items SET " + set + " WHERE id = :id", p);
        return media(null, null).stream().filter(m -> m.id().equals(id)).findFirst().orElseThrow();
    }

    /** Removes the item; the file goes too unless a banner, job or design still shows it. */
    @Transactional
    public void deleteMedia(UUID id) {
        String key = imageOf("media_items", id, "mediaItemNotFound");
        jdbc.update("DELETE FROM media_items WHERE id = :id", new MapSqlParameterSource("id", id));
        releaseIfUnused(key, null);
    }

    // ── banner / poster designs ─────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<BannerDesign> designs() {
        return jdbc.query("SELECT * FROM banner_designs ORDER BY updated_at DESC, id LIMIT 500", new MapSqlParameterSource(),
                (rs, i) -> toDesign(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("template_id"),
                        rs.getString("data"), rs.getString("preview_key"),
                        rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant()));
    }

    @Transactional
    public BannerDesign createDesign(UUID user, DesignInput in) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO banner_designs (id, name, template_id, data, preview_key, created_by)
                VALUES (:id, :name, :template, CAST(:data AS jsonb), :preview, :user)
                """, new MapSqlParameterSource()
                .addValue("id", id).addValue("name", in.name().trim()).addValue("template", trim(in.templateId()))
                .addValue("data", designData(in)).addValue("preview", blankToNull(images.toKey(in.preview())))
                .addValue("user", user));
        return design(id);
    }

    @Transactional
    public BannerDesign updateDesign(UUID id, DesignInput in) {
        BannerDesign old = design(id);
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        StringBuilder set = new StringBuilder("updated_at = now()");
        if (in.name() != null) set(set, p, "name", in.name().trim());
        if (in.templateId() != null) set(set, p, "template_id", in.templateId().trim());
        if (in.textElements() != null || in.images() != null) {
            DesignInput merged = new DesignInput(null, null,
                    in.textElements() != null ? in.textElements() : old.textElements(),
                    in.images() != null ? in.images() : old.images(), null);
            set.append(", data = CAST(:data AS jsonb)");
            p.addValue("data", designData(merged));
        }
        String preview = images.toKey(in.preview());
        if (preview != null) set(set, p, "preview_key", blankToNull(preview));
        String oldPreviewKey = jdbc.queryForObject("SELECT preview_key FROM banner_designs WHERE id = :id", p, String.class);
        jdbc.update("UPDATE banner_designs SET " + set + " WHERE id = :id", p);
        if (preview != null) releaseIfUnused(oldPreviewKey, preview);
        return design(id);
    }

    @Transactional
    public void deleteDesign(UUID id) {
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        design(id);
        String preview = jdbc.queryForObject("SELECT preview_key FROM banner_designs WHERE id = :id", p, String.class);
        jdbc.update("DELETE FROM banner_designs WHERE id = :id", p);
        releaseIfUnused(preview, null);
    }

    private BannerDesign design(UUID id) {
        return designs().stream().filter(d -> d.id().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("bannerDesignNotFound", id));
    }

    /** {textElements: [flat rows], images: {zoneId: key}}; image values must be uploaded CMS pictures. */
    private String designData(DesignInput in) {
        List<Map<String, Object>> text = JsonRows.rows(in.textElements(), 30, 2000, "invalidBannerDesign", null);
        if (text.size() > 100) throw new BadRequestException("invalidBannerDesign", "textElements");
        Map<String, String> imgs = new LinkedHashMap<>();
        if (in.images() != null) {
            if (in.images().size() > 50) throw new BadRequestException("invalidBannerDesign", "images");
            in.images().forEach((zone, value) -> {
                if (zone == null || !JsonRows.ROW_ID.matcher(zone).matches()) throw new BadRequestException("invalidBannerDesign", zone);
                String key = images.toKey(value);
                if (key != null && !key.isBlank()) imgs.put(zone, key);
            });
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("textElements", text);
        data.put("images", imgs);
        return objectMapper.writeValueAsString(data);
    }

    @SuppressWarnings("unchecked")
    private BannerDesign toDesign(UUID id, String name, String template, String json, String previewKey,
                                  Instant created, Instant updated) {
        Map<String, Object> data = json == null ? Map.of() : objectMapper.readValue(json, MAP);
        List<Map<String, Object>> text = (List<Map<String, Object>>) data.getOrDefault("textElements", List.of());
        Map<String, String> imgs = new LinkedHashMap<>();
        ((Map<String, Object>) data.getOrDefault("images", Map.of()))
                .forEach((zone, key) -> imgs.put(zone, images.url(String.valueOf(key))));
        return new BannerDesign(id, name, template, text, imgs, images.url(previewKey), created, updated);
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private String imageOf(String table, UUID id, String notFound) {
        String column = "banner_designs".equals(table) ? "preview_key" : "image_key";
        return jdbc.query("SELECT " + column + " FROM " + table + " WHERE id = :id", new MapSqlParameterSource("id", id),
                        (rs, i) -> Optional.ofNullable(rs.getString(1)))
                .stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(notFound, id))
                .orElse(null);
    }

    private void releaseIfUnused(String key, String keepKey) {
        images.releaseIfUnused(key, keepKey);
    }

    private static String href(String v) {
        String h = trim(v);
        // Internal paths or http(s) links only (no javascript: etc.).
        if (h.isEmpty() || h.startsWith("/") || h.startsWith("https://") || h.startsWith("http://")) return h;
        throw new BadRequestException("invalidHeroLink");
    }

    private static Integer positive(Integer v) {
        return v == null || v <= 0 ? null : v;
    }

    private static void set(StringBuilder set, MapSqlParameterSource p, String column, Object value) {
        set.append(", ").append(column).append(" = :").append(column);
        p.addValue(column, value);
    }

    private static String trim(String v) {
        return v == null ? "" : v.trim();
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v;
    }
}
