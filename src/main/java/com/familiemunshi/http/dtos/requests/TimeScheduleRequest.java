package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** Create (name, collectionType required) or partial update (null keeps). `dates`: milestone → yyyy-MM-dd or "". */
@Schema(name = "TimeScheduleRequest")
public record TimeScheduleRequest(
        @Size(min = 1, max = 200) String name,
        @Pattern(regexp = "Main Collection|NOOS|Capsule Collection|Pre Collection") String collectionType,
        @Pattern(regexp = "|Q1|Q2|Q3|Q4") String quarter,
        @Size(max = 2000) String description,
        @Size(max = 40) Map<@Pattern(regexp = "[A-Za-z]{1,40}") String, String> dates
) {
}
