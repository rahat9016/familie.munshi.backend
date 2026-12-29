package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.CellComment;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Taxonomy rows; materials themselves are returned as flat maps (see MaterialService). */
public final class MaterialResponses {

    private MaterialResponses() {
    }

    public record MaterialClassResponse(UUID id, String materialType, String name, int position, Instant createdAt,
                                        Map<String, CellComment> cellComments) {
    }

    public record MaterialSubClassResponse(UUID id, UUID classId, String name, int position, Instant createdAt,
                                           Map<String, CellComment> cellComments) {
    }
}
