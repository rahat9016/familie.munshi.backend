package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.CellComment;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shapes match the admin panel's ITimeSchedule / IOtherOption. */
public final class PlaybookResponses {

    private PlaybookResponses() {
    }

    public record TimeScheduleResponse(UUID id, String name, String collectionType, String quarter, String description,
                                       Map<String, String> dates, int position, Instant createdAt, Instant modifiedAt,
                                       Map<String, CellComment> cellComments) {
    }

    public record PlaybookOptionResponse(UUID id, String name, String type, String applicationArea, String description,
                                         List<String> images, int position, Instant createdAt,
                                         Map<String, CellComment> cellComments) {
    }
}
