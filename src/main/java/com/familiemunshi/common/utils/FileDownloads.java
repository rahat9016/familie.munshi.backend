package com.familiemunshi.common.utils;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Streams an uploaded file back to the admin panel without letting the browser run it. */
public final class FileDownloads {

    private FileDownloads() {
    }

    public static ResponseEntity<InputStreamResource> attachment(String fileName, String storedContentType,
                                                                 long size, InputStream body) {
        return ResponseEntity.ok()
                .contentType(safeContentType(storedContentType))
                .contentLength(size)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "sandbox")
                .body(new InputStreamResource(body));
    }

    /** Same headers, shown in place (images, video, PDF previews) instead of downloaded. */
    public static ResponseEntity<InputStreamResource> inline(String storedContentType, long size, InputStream body) {
        return ResponseEntity.ok()
                .contentType(safeContentType(storedContentType))
                .contentLength(size)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "sandbox")
                .body(new InputStreamResource(body));
    }

    /** The stored type comes from the uploader: never echo anything that a browser would run. */
    public static MediaType safeContentType(String stored) {
        try {
            MediaType type = MediaType.parseMediaType(stored == null ? "" : stored);
            boolean inert = "image".equals(type.getType()) && !"svg+xml".equals(type.getSubtype())
                    || "video".equals(type.getType())
                    || MediaType.APPLICATION_PDF.equalsTypeAndSubtype(type)
                    || MediaType.TEXT_PLAIN.equalsTypeAndSubtype(type)
                    || "text".equals(type.getType()) && "csv".equals(type.getSubtype());
            return inert ? type : MediaType.APPLICATION_OCTET_STREAM;
        } catch (RuntimeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }
}
