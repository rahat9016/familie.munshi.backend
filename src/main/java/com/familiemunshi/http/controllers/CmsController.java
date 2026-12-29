package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.ReorderRequest;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CmsService;
import com.familiemunshi.service.CmsService.BannerDesign;
import com.familiemunshi.service.CmsService.DesignInput;
import com.familiemunshi.service.CmsService.HeroBanner;
import com.familiemunshi.service.CmsService.HeroInput;
import com.familiemunshi.service.CmsService.MediaItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Website content", description = "Hero banners, media gallery and banner/poster designs")
@RestController
@RequestMapping(API_BASE)
@RequiredArgsConstructor
public class CmsController {

    public record CreateHeroRequest(@NotBlank @Size(max = 100) String title, @Size(max = 500) String description,
                                    @Size(max = 60) String ctaLabel, @Size(max = 500) String ctaHref,
                                    @Size(max = 2000) String image, @Size(max = 30) String bgColor,
                                    @Size(max = 30) String textColor, Boolean isActive) {
    }

    public record UpdateHeroRequest(@Size(min = 1, max = 100) String title, @Size(max = 500) String description,
                                    @Size(max = 60) String ctaLabel, @Size(max = 500) String ctaHref,
                                    @Size(max = 2000) String image, @Size(max = 30) String bgColor,
                                    @Size(max = 30) String textColor, Boolean isActive) {
    }

    public record UpdateMediaRequest(@Size(max = 255) String name, String category) {
    }

    public record CreateDesignRequest(@NotBlank @Size(max = 200) String name, @Size(max = 100) String templateId,
                                      List<Map<String, Object>> textElements, Map<String, String> images,
                                      @Size(max = 2000) String preview) {
    }

    public record UpdateDesignRequest(@Size(min = 1, max = 200) String name, @Size(max = 100) String templateId,
                                      List<Map<String, Object>> textElements, Map<String, String> images,
                                      @Size(max = 2000) String preview) {
    }

    private final CmsService cms;

    // ── hero banners ────────────────────────────────────────────────────

    @GetMapping(PUBLIC_SHOP + HERO_BANNERS)
    @Operation(summary = "Active Home page banners in display order (public).")
    public ResponseEntity<SuccessResponse<List<HeroBanner>>> publicHero() {
        return ResponseEntity.ok(SuccessResponse.of("Hero banners", cms.heroBanners(true)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_VIEW')")
    @GetMapping(HERO_BANNERS)
    public ResponseEntity<SuccessResponse<List<HeroBanner>>> hero() {
        return ResponseEntity.ok(SuccessResponse.of("Hero banners", cms.heroBanners(false)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_CREATE')")
    @PostMapping(value = HERO_BANNERS, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Add a banner at the end; image is a URL or key from POST /cms-images.")
    public ResponseEntity<SuccessResponse<HeroBanner>> createHero(@Valid @RequestBody CreateHeroRequest r) {
        HeroBanner b = cms.createHero(new HeroInput(r.title(), r.description(), r.ctaLabel(), r.ctaHref(), r.image(),
                r.bgColor(), r.textColor(), r.isActive()));
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Hero banner created successfully", b));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_UPDATE')")
    @PatchMapping(value = HERO_BANNERS + ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SuccessResponse<HeroBanner>> updateHero(@PathVariable UUID id, @Valid @RequestBody UpdateHeroRequest r) {
        HeroBanner b = cms.updateHero(id, new HeroInput(r.title(), r.description(), r.ctaLabel(), r.ctaHref(), r.image(),
                r.bgColor(), r.textColor(), r.isActive()));
        return ResponseEntity.ok(SuccessResponse.of("Hero banner updated successfully", b));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_DELETE')")
    @DeleteMapping(HERO_BANNERS + ID)
    public ResponseEntity<SuccessResponse<Void>> deleteHero(@PathVariable UUID id) {
        cms.deleteHero(id);
        return ResponseEntity.ok(SuccessResponse.of("Hero banner deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_UPDATE')")
    @PutMapping(value = HERO_BANNERS + ORDER, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SuccessResponse<List<HeroBanner>>> reorderHero(@Valid @RequestBody ReorderRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Hero banners reordered successfully", cms.reorderHero(r.getIds())));
    }

    // ── media gallery ───────────────────────────────────────────────────

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_VIEW')")
    @GetMapping(MEDIA)
    @Operation(summary = "Gallery pictures, newest first; category = product | category | other.")
    public ResponseEntity<SuccessResponse<List<MediaItem>>> media(@RequestParam(required = false) String category,
                                                                  @RequestParam(required = false) String search) {
        return ResponseEntity.ok(SuccessResponse.of("Media retrieved successfully", cms.media(category, search)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_CREATE')")
    @PostMapping(value = MEDIA, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload one JPG/PNG/WEBP picture to the gallery.")
    public ResponseEntity<SuccessResponse<MediaItem>> upload(Authentication auth, @RequestPart("file") MultipartFile file,
                                                             @RequestParam(required = false) String name,
                                                             @RequestParam(required = false) String category,
                                                             @RequestParam(required = false) Integer width,
                                                             @RequestParam(required = false) Integer height) {
        MediaItem m = cms.uploadMedia(UUID.fromString(auth.getName()), file, name, category, width, height);
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Image uploaded successfully", m));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_UPDATE')")
    @PatchMapping(value = MEDIA + ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SuccessResponse<MediaItem>> updateMedia(@PathVariable UUID id, @Valid @RequestBody UpdateMediaRequest r) {
        return ResponseEntity.ok(SuccessResponse.of("Image updated successfully", cms.renameMedia(id, r.name(), r.category())));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_DELETE')")
    @DeleteMapping(MEDIA + ID)
    public ResponseEntity<SuccessResponse<Void>> deleteMedia(@PathVariable UUID id) {
        cms.deleteMedia(id);
        return ResponseEntity.ok(SuccessResponse.of("Image deleted successfully", null));
    }

    // ── banner / poster designs ─────────────────────────────────────────

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_VIEW')")
    @GetMapping(BANNER_DESIGNS)
    public ResponseEntity<SuccessResponse<List<BannerDesign>>> designs() {
        return ResponseEntity.ok(SuccessResponse.of("Designs retrieved successfully", cms.designs()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_CREATE')")
    @PostMapping(value = BANNER_DESIGNS, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Save a design: template id, text layers and zone pictures (CMS image URLs).")
    public ResponseEntity<SuccessResponse<BannerDesign>> createDesign(Authentication auth, @Valid @RequestBody CreateDesignRequest r) {
        BannerDesign d = cms.createDesign(UUID.fromString(auth.getName()),
                new DesignInput(r.name(), r.templateId(), r.textElements(), r.images(), r.preview()));
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Design saved successfully", d));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_UPDATE')")
    @PatchMapping(value = BANNER_DESIGNS + ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SuccessResponse<BannerDesign>> updateDesign(@PathVariable UUID id, @Valid @RequestBody UpdateDesignRequest r) {
        BannerDesign d = cms.updateDesign(id, new DesignInput(r.name(), r.templateId(), r.textElements(), r.images(), r.preview()));
        return ResponseEntity.ok(SuccessResponse.of("Design saved successfully", d));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CMS_DELETE')")
    @DeleteMapping(BANNER_DESIGNS + ID)
    public ResponseEntity<SuccessResponse<Void>> deleteDesign(@PathVariable UUID id) {
        cms.deleteDesign(id);
        return ResponseEntity.ok(SuccessResponse.of("Design deleted successfully", null));
    }
}
