package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.CellComment;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shapes match the admin panel's ICareLabel / IGeneralInfo. */
public final class CareLabelResponses {

    private CareLabelResponses() {
    }

    public record CareLabelResponse(UUID id, String code, String name, String careType, String purpose, String symbol,
                                    String german, String english, List<String> languages,
                                    Map<String, String> translations, String image, boolean active, int position,
                                    Instant modifiedAt, Map<String, CellComment> cellComments) {
    }

    public record CareGeneralInfoResponse(UUID id, String code, String name, String infoType, String purpose,
                                          int position, Instant modifiedAt, Map<String, CellComment> cellComments) {
    }
}
