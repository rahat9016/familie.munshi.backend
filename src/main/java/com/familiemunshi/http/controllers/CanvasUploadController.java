package com.familiemunshi.http.controllers;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.PlmImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

/**
 * The signed-in user's canvas "My Uploads" (newest 40 kept). The picture is
 * uploaded through /plm-images first; this list only remembers it.
 */
@Tag(name = "Canvas uploads", description = "Personal picture list of the style canvas")
@RestController
@RequestMapping(API_BASE + CANVAS_UPLOADS)
@RequiredArgsConstructor
@PreAuthorize("@permissionAuthorizationService.hasAnyPermission(authentication, 'STYLE_VIEW', 'STYLE_UPDATE')")
public class CanvasUploadController {

    private static final int KEEP = 40;

    public record CanvasUploadRequest(@NotBlank @Size(max = 2000) String image) {
    }

    public record CanvasUpload(UUID id, String url) {
    }

    private final JdbcTemplate jdbc;
    private final PlmImageService images;

    @GetMapping
    @Operation(summary = "My uploads, newest first.")
    public ResponseEntity<SuccessResponse<List<CanvasUpload>>> mine(Authentication auth) {
        return ResponseEntity.ok(SuccessResponse.of("Canvas uploads", list(user(auth))));
    }

    @PostMapping
    @Transactional
    @Operation(summary = "Remember an uploaded picture (URL or key from /plm-images); returns the list.")
    public ResponseEntity<SuccessResponse<List<CanvasUpload>>> add(Authentication auth,
                                                                   @Valid @RequestBody CanvasUploadRequest request) {
        String key = images.toKey(request.image());
        if (key == null || key.isBlank()) throw new BadRequestException("canvasUploadImageRequired");
        UUID user = user(auth);
        jdbc.update("INSERT INTO canvas_uploads (id, user_id, image_key) VALUES (?, ?, ?)", UUID.randomUUID(), user, key);
        jdbc.update("""
                DELETE FROM canvas_uploads WHERE user_id = ? AND id NOT IN
                  (SELECT id FROM canvas_uploads WHERE user_id = ? ORDER BY created_at DESC, id LIMIT ?)
                """, user, user, KEEP);
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Canvas upload saved", list(user)));
    }

    @DeleteMapping(ID)
    @Operation(summary = "Forget one of my uploads; returns the list.")
    public ResponseEntity<SuccessResponse<List<CanvasUpload>>> remove(Authentication auth, @PathVariable UUID id) {
        UUID user = user(auth);
        if (jdbc.update("DELETE FROM canvas_uploads WHERE id = ? AND user_id = ?", id, user) == 0) {
            throw new ResourceNotFoundException("canvasUploadNotFound", id);
        }
        return ResponseEntity.ok(SuccessResponse.of("Canvas upload removed", list(user)));
    }

    private List<CanvasUpload> list(UUID user) {
        return jdbc.query("SELECT id, image_key FROM canvas_uploads WHERE user_id = ? ORDER BY created_at DESC, id",
                (rs, i) -> new CanvasUpload(rs.getObject("id", UUID.class), images.url(rs.getString("image_key"))), user);
    }

    private static UUID user(Authentication auth) {
        return UUID.fromString(auth.getName());
    }
}
