package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.jpa.daos.SizeLibraryJson;
import com.familiemunshi.service.entities.CellComment;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shapes match the admin panel's types in src/types/sizeChart. */
public final class SizeLibraryResponses {

    private SizeLibraryResponses() {
    }

    public record SizeResponse(UUID id, String name, String dimensionType, Map<String, String> sizeTypes,
                               boolean priceTag, int position, Map<String, CellComment> cellComments,
                               Instant createdAt) {
    }

    public record SizeRangeResponse(UUID id, String name, String image, String defaultSize, boolean grading,
                                    @JsonInclude(JsonInclude.Include.ALWAYS) Integer dimensional,
                                    Map<String, List<String>> selection, List<String> enabledCells,
                                    List<String> approvedSizes, Instant approvedAt,
                                    List<SizeLibraryJson.GradingRow> rows, int position,
                                    Map<String, CellComment> cellComments, Instant createdAt) {
    }

    public record PomResponse(UUID id, String code, String description, String image, boolean active, int position,
                              Map<String, CellComment> cellComments, Instant createdAt) {
    }

    /** Measurement row with its cell comments (keyed by column) merged in. */
    public record MeasurementRowResponse(String id, String kind, String pomId, String pomCode, String description,
                                         String specialDescription, String comment, Boolean aiConnect, String length,
                                         Map<String, String> values, Boolean autoGraded,
                                         Map<String, CellComment> cellComments) {
        public static MeasurementRowResponse of(SizeLibraryJson.MeasurementRow r, Map<String, CellComment> comments) {
            return new MeasurementRowResponse(r.id(), r.kind(), r.pomId(), r.pomCode(), r.description(),
                    r.specialDescription(), r.comment(), r.aiConnect(), r.length(), r.values(), r.autoGraded(),
                    comments == null ? Map.of() : comments);
        }
    }

    public record SizeChartTemplateResponse(UUID id, String name, String category, String fit, String division,
                                            String image, String additionalImage, String gprDescription,
                                            String gprHistory, UUID sizeRangeId, String status, String unit,
                                            Map<String, String> info, List<MeasurementRowResponse> rows,
                                            List<AttachmentResponse> documents, int position,
                                            Map<String, CellComment> cellComments, Instant createdAt) {
    }
}
