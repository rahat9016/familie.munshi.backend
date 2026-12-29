package com.familiemunshi.jpa.daos;

import java.util.Map;

/**
 * Nested grid rows stored as jsonb; always loaded and saved whole with their owner.
 * Flags are boxed so clients may omit them; SizeLibraryRows turns null into false.
 */
public final class SizeLibraryJson {

    private SizeLibraryJson() {
    }

    /** "Group to Size Chart Info" row of a size range: a value per size column. */
    public record GradingRow(String id, String label, Boolean aiConnect, Map<String, String> values) {
    }

    /** Measurement chart row of a template (kind "pom" or "divider"); values per size name. */
    public record MeasurementRow(
            String id,
            String kind,
            String pomId,
            String pomCode,
            String description,
            String specialDescription,
            String comment,
            Boolean aiConnect,
            String length,
            Map<String, String> values,
            Boolean autoGraded
    ) {
    }
}
