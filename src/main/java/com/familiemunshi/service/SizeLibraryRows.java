package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.jpa.daos.SizeLibraryJson.GradingRow;
import com.familiemunshi.jpa.daos.SizeLibraryJson.MeasurementRow;

import java.util.*;
import java.util.regex.Pattern;

/** Validation and normalisation of the nested grids saved as jsonb. */
final class SizeLibraryRows {

    /** Row ids double as cell-comment row keys. */
    private static final Pattern ROW_ID = Pattern.compile("^[A-Za-z0-9_.:|\\-]{1,100}$");
    private static final int MAX_VALUES = 300;
    private static final int MAX_TEXT = 2000;

    private SizeLibraryRows() {
    }

    static List<GradingRow> grading(List<GradingRow> rows) {
        Set<String> ids = new HashSet<>();
        List<GradingRow> out = new ArrayList<>();
        for (GradingRow r : rows) {
            if (r == null) continue;
            String id = rowId(r.id(), ids);
            out.add(new GradingRow(id, text(r.label(), 120), Boolean.TRUE.equals(r.aiConnect()), values(r.values())));
        }
        return out;
    }

    static List<MeasurementRow> measurement(List<MeasurementRow> rows) {
        Set<String> ids = new HashSet<>();
        List<MeasurementRow> out = new ArrayList<>();
        for (MeasurementRow r : rows) {
            if (r == null) continue;
            String id = rowId(r.id(), ids);
            String kind = r.kind() == null ? "pom" : r.kind();
            if (!kind.equals("pom") && !kind.equals("divider")) throw new BadRequestException("invalidSizeLibraryRow", "kind");
            out.add(new MeasurementRow(id, kind, blankToNull(text(r.pomId(), 100)), text(r.pomCode(), 50),
                    text(r.description(), MAX_TEXT), text(r.specialDescription(), MAX_TEXT), text(r.comment(), MAX_TEXT),
                    Boolean.TRUE.equals(r.aiConnect()), blankToNull(text(r.length(), 50)), values(r.values()),
                    Boolean.TRUE.equals(r.autoGraded())));
        }
        return out;
    }

    static List<String> rowIds(List<MeasurementRow> rows) {
        return rows.stream().map(MeasurementRow::id).toList();
    }

    private static String rowId(String id, Set<String> seen) {
        if (id == null || !ROW_ID.matcher(id).matches() || !seen.add(id)) {
            throw new BadRequestException("invalidSizeLibraryRow", "id");
        }
        return id;
    }

    private static Map<String, String> values(Map<String, String> values) {
        if (values == null) return new LinkedHashMap<>();
        if (values.size() > MAX_VALUES) throw new BadRequestException("invalidSizeLibraryRow", "values");
        Map<String, String> out = new LinkedHashMap<>();
        values.forEach((k, v) -> {
            if (k == null || k.length() > 120) throw new BadRequestException("invalidSizeLibraryRow", "values");
            out.put(k, text(v, 100));
        });
        return out;
    }

    private static String text(String v, int max) {
        String t = v == null ? "" : v;
        if (t.length() > max) throw new BadRequestException("invalidSizeLibraryRow", "text");
        return t;
    }

    private static String blankToNull(String v) {
        return v == null || v.isEmpty() ? null : v;
    }

    /** "Name (copy)", "Name (copy 2)" … not in `taken` (case-insensitive). */
    static String copyName(String name, Collection<String> taken, int maxLength) {
        Set<String> lower = new HashSet<>();
        taken.forEach(t -> lower.add(t.toLowerCase(Locale.ROOT)));
        String candidate = name + " (copy)";
        for (int n = 2; lower.contains(candidate.toLowerCase(Locale.ROOT)); n++) candidate = name + " (copy " + n + ")";
        if (candidate.length() > maxLength) throw new BadRequestException("sizeLibraryNameTooLong", maxLength);
        return candidate;
    }
}
