package com.familiemunshi.service.support;

import com.familiemunshi.common.exceptions.BadRequestException;

import java.util.*;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Validation of free-form nested rows / field maps that a module stores as
 * jsonb: flat maps with string, boolean or number values only.
 */
public final class JsonRows {

    /** Row ids double as cell-comment row keys. */
    public static final Pattern ROW_ID = Pattern.compile("^[A-Za-z0-9_.:|\\-]{1,100}$");
    private static final Pattern FIELD = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,59}$");

    private JsonRows() {
    }

    /**
     * Flat field map: keys like "consumptionPrice", values string (≤ maxText),
     * boolean or number. `errorKey` gets the offending key as parameter.
     */
    public static Map<String, Object> fields(Map<String, Object> input, int maxKeys, int maxText,
                                             Set<String> forbidden, String errorKey) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (input == null) return out;
        if (input.size() > maxKeys) throw new BadRequestException(errorKey, "too many fields");
        input.forEach((k, v) -> {
            if (k == null || !FIELD.matcher(k).matches() || forbidden.contains(k)) throw new BadRequestException(errorKey, k);
            out.put(k, primitive(v, maxText, errorKey, k));
        });
        return out;
    }

    /**
     * List of flat rows, each with a unique `id`; `perRow` may rewrite values
     * (e.g. image URL → stored key).
     */
    public static List<Map<String, Object>> rows(List<Map<String, Object>> input, int maxKeys, int maxText,
                                                 String errorKey, UnaryOperator<Map<String, Object>> perRow) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (input == null) return out;
        Set<String> ids = new HashSet<>();
        for (Map<String, Object> row : input) {
            if (row == null) continue;
            Object id = row.get("id");
            if (!(id instanceof String s) || !ROW_ID.matcher(s).matches() || !ids.add(s)) {
                throw new BadRequestException(errorKey, "id");
            }
            Map<String, Object> clean = fields(row, maxKeys, maxText, Set.of(), errorKey);
            out.add(perRow == null ? clean : perRow.apply(clean));
        }
        return out;
    }

    private static Object primitive(Object v, int maxText, String errorKey, String key) {
        if (v == null) return null;
        if (v instanceof String s) {
            if (s.length() > maxText) throw new BadRequestException(errorKey, key);
            return s;
        }
        if (v instanceof Boolean || v instanceof Number) return v;
        throw new BadRequestException(errorKey, key);
    }
}
