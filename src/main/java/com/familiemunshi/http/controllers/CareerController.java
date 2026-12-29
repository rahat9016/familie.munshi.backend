package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.PaginatedResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.CareerService;
import com.familiemunshi.service.CareerService.Applicant;
import com.familiemunshi.service.CareerService.Career;
import com.familiemunshi.service.CareerService.CareerInput;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Careers", description = "Job openings and applicants")
@RestController
@RequestMapping(API_BASE)
@RequiredArgsConstructor
@Validated
public class CareerController {

    public record CreateCareerRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 2000) String image,
            @NotBlank @Size(max = 100) String salaryRange,
            @NotBlank @Size(max = 100_000) String description,
            @NotNull @Min(1) @Max(10_000) Integer vacancy,
            @NotBlank @Size(max = 200) String location,
            @NotBlank @Size(max = 200) String experience,
            @NotNull LocalDate deadline,
            Boolean status) {
    }

    public record UpdateCareerRequest(
            @Size(min = 1, max = 200) String title,
            @Size(max = 2000) String image,
            @Size(min = 1, max = 100) String salaryRange,
            @Size(min = 1, max = 100_000) String description,
            @Min(1) @Max(10_000) Integer vacancy,
            @Size(min = 1, max = 200) String location,
            @Size(min = 1, max = 200) String experience,
            LocalDate deadline,
            Boolean status) {
    }

    private final CareerService careers;

    // ── admin ───────────────────────────────────────────────────────────

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CAREER_VIEW')")
    @GetMapping(CAREERS)
    @Operation(summary = "Job openings, newest first; status = active | inactive.")
    public ResponseEntity<PaginatedResponse<Career>> list(@RequestParam(defaultValue = "1") @Min(1) int page,
                                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
                                                          @RequestParam(required = false) String search,
                                                          @RequestParam(required = false) String status) {
        Page<Career> result = careers.page(page, limit, search, status);
        return ResponseEntity.ok(PaginatedResponse.of("Careers retrieved successfully", result, result.getContent()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CAREER_VIEW')")
    @GetMapping(CAREERS + ID)
    public ResponseEntity<SuccessResponse<Career>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Career retrieved successfully", careers.get(id)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CAREER_CREATE')")
    @PostMapping(value = CAREERS, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create; image is a URL or key from POST /cms-images.")
    public ResponseEntity<SuccessResponse<Career>> create(@Valid @RequestBody CreateCareerRequest r) {
        Career c = careers.create(new CareerInput(r.title(), r.image(), r.salaryRange(), r.description(), r.vacancy(),
                r.location(), r.experience(), r.deadline(), r.status()));
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Career created successfully", c));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CAREER_UPDATE')")
    @PatchMapping(value = CAREERS + ID, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Partial update; image \"\" removes the picture.")
    public ResponseEntity<SuccessResponse<Career>> update(@PathVariable UUID id, @Valid @RequestBody UpdateCareerRequest r) {
        Career c = careers.update(id, new CareerInput(r.title(), r.image(), r.salaryRange(), r.description(), r.vacancy(),
                r.location(), r.experience(), r.deadline(), r.status()));
        return ResponseEntity.ok(SuccessResponse.of("Career updated successfully", c));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CAREER_DELETE')")
    @DeleteMapping(CAREERS + ID)
    @Operation(summary = "Delete with its applications and resumes.")
    public ResponseEntity<SuccessResponse<Void>> delete(@PathVariable UUID id) {
        careers.delete(id);
        return ResponseEntity.ok(SuccessResponse.of("Career deleted successfully", null));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CAREER_VIEW')")
    @GetMapping(CAREER_APPLICANTS)
    @Operation(summary = "Applications, newest first; optional careerId filter.")
    public ResponseEntity<PaginatedResponse<Applicant>> applicants(@RequestParam(defaultValue = "1") @Min(1) int page,
                                                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
                                                                   @RequestParam(required = false) String search,
                                                                   @RequestParam(required = false) UUID careerId) {
        Page<Applicant> result = careers.applicants(page, limit, search, careerId);
        return ResponseEntity.ok(PaginatedResponse.of("Applicants retrieved successfully", result, result.getContent()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CAREER_VIEW')")
    @GetMapping(CAREER_APPLICANTS + ID + "/resume")
    @Operation(summary = "Download the applicant's resume.")
    public ResponseEntity<InputStreamResource> resume(@PathVariable UUID id) {
        CareerService.Resume r = careers.resume(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(r.filename(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new InputStreamResource(r.content()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CAREER_DELETE')")
    @DeleteMapping(CAREER_APPLICANTS + ID)
    public ResponseEntity<SuccessResponse<Void>> deleteApplicant(@PathVariable UUID id) {
        careers.deleteApplicant(id);
        return ResponseEntity.ok(SuccessResponse.of("Applicant deleted successfully", null));
    }

    // ── public website ──────────────────────────────────────────────────

    @GetMapping(PUBLIC_SHOP + CAREERS)
    @Operation(summary = "Open positions (active, deadline not passed).")
    public ResponseEntity<SuccessResponse<List<Career>>> open() {
        return ResponseEntity.ok(SuccessResponse.of("Open positions", careers.open()));
    }

    @GetMapping(PUBLIC_SHOP + CAREERS + ID)
    public ResponseEntity<SuccessResponse<Career>> openOne(@PathVariable UUID id) {
        return ResponseEntity.ok(SuccessResponse.of("Open position", careers.openOne(id)));
    }

    @PostMapping(value = PUBLIC_SHOP + CAREERS + ID + "/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Apply with a PDF/DOC/DOCX resume (max 5 MB); one application per e-mail and job.")
    public ResponseEntity<SuccessResponse<Applicant>> apply(@PathVariable UUID id,
                                                            @RequestParam @NotBlank @Size(max = 200) String name,
                                                            @RequestParam @NotBlank @Email @Size(max = 320) String email,
                                                            @RequestParam @NotBlank @Size(max = 30) String phone,
                                                            @RequestParam(required = false) @Size(max = 5000) String coverLetter,
                                                            @RequestPart("resume") MultipartFile resume) {
        Applicant a = careers.apply(id, new CareerService.ApplicationInput(name, email, phone, coverLetter), resume);
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Application received", a));
    }
}
