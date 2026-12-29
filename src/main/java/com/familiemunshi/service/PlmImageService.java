package com.familiemunshi.service;

import com.familiemunshi.common.component.StorageFileSupport;
import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Images shown in PLM grids (POM sketches, size range pictures, template
 * images, …). Entities store the object key; responses carry a fresh URL
 * (storage URLs are signed and expire). Clients send back whatever they got:
 * a URL from this service, a bare key, or "" to clear.
 * Duplicated rows share keys, so replaced images are not deleted here
 * (an orphan sweep can remove unreferenced keys later).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlmImageService {

    private static final String PREFIX = "public/" + StorageFileSupport.PLM_IMAGES + "/";
    private static final Pattern KEY = Pattern.compile(
            Pattern.quote(PREFIX) + "[0-9a-fA-F-]{36}\\.(?:jpg|jpeg|png|webp)");

    private final FileStorageService fileStorageService;

    public record Uploaded(String key, String url) {
    }

    public Uploaded upload(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException("plmImageRequired");
        String key = fileStorageService.uploadPublicFile(file, StorageFileSupport.PLM_IMAGES);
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

    /**
     * Key to store for a client value: null keeps the current value (PATCH),
     * "" clears, otherwise a key or a URL this service produced.
     */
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
                // fall through to the error below
            }
        }
        throw new BadRequestException("invalidPlmImage");
    }

    /** Marker for a stored image key inside free-form JSON documents. */
    public static final String TREE_KEY_PREFIX = "plm-image:";

    /**
     * Free-form JSON (workspace sections, style properties) going in: every
     * image URL this service produced becomes a stored key marker; inline
     * image data URLs are rejected (clients upload them first). Other strings,
     * e.g. external links or "video:" ids, are kept as they are.
     */
    public Object encodeTree(Object node) {
        return switch (node) {
            case Map<?, ?> map -> {
                Map<String, Object> out = new java.util.LinkedHashMap<>();
                map.forEach((k, v) -> out.put(String.valueOf(k), encodeTree(v)));
                yield out;
            }
            case List<?> list -> list.stream().map(this::encodeTree).toList();
            case String text -> encodeText(text);
            case null, default -> node;
        };
    }

    /** Free-form JSON going out: stored key markers become fresh URLs. */
    public Object decodeTree(Object node) {
        return switch (node) {
            case Map<?, ?> map -> {
                Map<String, Object> out = new java.util.LinkedHashMap<>();
                map.forEach((k, v) -> out.put(String.valueOf(k), decodeTree(v)));
                yield out;
            }
            case List<?> list -> list.stream().map(this::decodeTree).toList();
            case String text when text.startsWith(TREE_KEY_PREFIX) -> url(text.substring(TREE_KEY_PREFIX.length()));
            case null, default -> node;
        };
    }

    private String encodeText(String text) {
        if (text.startsWith("data:image/")) throw new BadRequestException("inlineImageNotAllowed");
        if (!(text.startsWith("http://") || text.startsWith("https://")) || !text.contains(PREFIX)) return text;
        try {
            return TREE_KEY_PREFIX + toKey(text);
        } catch (BadRequestException e) {
            return text;
        }
    }
}
