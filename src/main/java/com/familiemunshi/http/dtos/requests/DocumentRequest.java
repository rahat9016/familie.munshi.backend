package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

/**
 * Create (id, section, name, documentType required; the id is made by the
 * client so the file can be stored under it first) or partial update.
 * `image`: thumbnail URL/key from /plm-images, "" clears.
 */
@Schema(name = "DocumentRequest")
public record DocumentRequest(UUID id,
                              @Pattern(regexp = "company|personnel") String section,
                              @Size(min = 1, max = 300) String name,
                              @Size(max = 4000) String description,
                              @Size(min = 1, max = 60) String documentType,
                              @Size(max = 200) String personName,
                              @Size(max = 60) String certificateNo,
                              @Size(max = 3) Map<String, Object> file,
                              Boolean clearFile,
                              @Size(max = 2000) String image) {
}
