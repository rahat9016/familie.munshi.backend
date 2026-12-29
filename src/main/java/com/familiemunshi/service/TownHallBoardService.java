package com.familiemunshi.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Town Hall boards built from real data: the article board (one launched
 * style, a row per colorway), the product board (where its pieces are and
 * what they earned) and the order pipeline (open web-shop orders by stage).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TownHallBoardService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("dd.MM");

    private final NamedParameterJdbcTemplate jdbc;
    private final ZoneId zone = ZoneId.systemDefault();

    /** Counts one product page view (public; unknown styles are ignored). */
    @Transactional
    public void countView(String number) {
        jdbc.update("""
                INSERT INTO published_style_views (style_number, views)
                SELECT style_number, 1 FROM published_styles WHERE style_number = :n
                ON CONFLICT (style_number) DO UPDATE SET views = published_style_views.views + 1, updated_at = now()
                """, new MapSqlParameterSource("n", number));
    }

    /** All boards for one style; default = the most recently launched style. */
    public Map<String, Object> boards(String style) {
        String number = style != null && !style.isBlank() ? style.trim() : jdbc.queryForList(
                "SELECT style_number FROM published_styles ORDER BY published_at DESC LIMIT 1",
                new MapSqlParameterSource(), String.class).stream().findFirst().orElse(null);
        List<Map<String, Object>> launched = jdbc.queryForList("""
                SELECT p.style_number AS number, COALESCE(p.data ->> 'title', '') AS title
                FROM published_styles p ORDER BY p.published_at DESC LIMIT 200
                """, new MapSqlParameterSource());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("styles", launched);
        out.put("articleInfo", number == null ? Map.of("articleNumber", "", "rows", List.of()) : article(number));
        out.put("productInfo", number == null ? Map.of("poNumber", "", "rows", List.of()) : product(number));
        out.put("orderPipeline", pipeline());
        return out;
    }

    // ── article board ───────────────────────────────────────────────────

    private Map<String, Object> article(String number) {
        MapSqlParameterSource p = new MapSqlParameterSource("n", number);
        Map<String, Object> head = jdbc.queryForList("""
                SELECT s.delivery_month, COALESCE(sp.name, s.supplier_id, '') AS supplier,
                       p.published_at, COALESCE(p.data ->> 'fit', '') AS fit,
                       COALESCE(NULLIF(p.data ->> 'price', '')::numeric, 0) AS price,
                       COALESCE(v.views, 0) AS views
                FROM styles s
                LEFT JOIN suppliers sp ON sp.id::text = s.supplier_id
                LEFT JOIN published_styles p ON p.style_number = s.style_number
                LEFT JOIN published_style_views v ON v.style_number = s.style_number
                WHERE s.style_number = :n
                """, p).stream().findFirst().orElse(null);
        if (head == null) return Map.of("articleNumber", number, "rows", List.of());

        String inspection = latestInspection(number);
        BigDecimal fob = fob(number);
        Instant published = head.get("published_at") == null ? null : ((java.sql.Timestamp) head.get("published_at")).toInstant();

        // Units per colorway: sold (open or delivered), failed (cancelled / returned), claims (return requests).
        Map<String, long[]> byColor = new LinkedHashMap<>();
        jdbc.query("""
                SELECT c ->> 'label' AS label, COALESCE(NULLIF(c ->> 'colorway', ''), c ->> 'code') AS colorway
                FROM published_styles p, jsonb_array_elements(CASE WHEN jsonb_typeof(p.data -> 'colors') = 'array'
                                                                   THEN p.data -> 'colors' ELSE '[]'::jsonb END) c
                WHERE p.style_number = :n
                """, p, rs -> {
            byColor.put(rs.getString("colorway") + "|" + rs.getString("label"), new long[3]);
        });
        jdbc.query("""
                SELECT i.colorway, i.color_label,
                       COALESCE(sum(i.qty) FILTER (WHERE o.status NOT IN ('CANCELLED', 'RETURNED')), 0) AS sold,
                       COALESCE(sum(i.qty) FILTER (WHERE o.status IN ('CANCELLED', 'RETURNED')), 0) AS failed,
                       (SELECT count(*) FROM shop_order_returns r JOIN shop_order_items ri ON ri.id = r.item_id
                        WHERE ri.style_number = :n AND ri.colorway = i.colorway) AS claims
                FROM shop_order_items i JOIN shop_orders o ON o.number = i.order_number
                WHERE i.style_number = :n GROUP BY i.colorway, i.color_label
                """, p, rs -> {
            long[] slot = byColor.computeIfAbsent(rs.getString("colorway") + "|" + rs.getString("color_label"), k -> new long[3]);
            slot[0] += rs.getLong("sold");
            slot[1] += rs.getLong("failed");
            slot[2] = rs.getLong("claims");
        });

        List<Map<String, Object>> rows = new ArrayList<>();
        long views = ((Number) head.get("views")).longValue();
        BigDecimal price = (BigDecimal) head.get("price");
        byColor.forEach((key, units) -> {
            String label = key.substring(key.indexOf('|') + 1);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("intendedMonth", blank((String) head.get("delivery_month")));
            row.put("colorway", label.isBlank() ? key.substring(0, key.indexOf('|')) : label);
            row.put("fit", blank((String) head.get("fit")));
            row.put("supplier", blank((String) head.get("supplier")));
            row.put("qualityInspection", inspection);
            row.put("publishingDate", published == null ? "—" : DAY.format(published.atZone(zone)));
            row.put("duration", published == null ? "—" : ChronoUnit.DAYS.between(published, Instant.now()) + " Days");
            row.put("numberOfViewers", views);
            row.put("retailPrice", price);
            row.put("fob", fob);
            row.put("successAmount", units[0]);
            row.put("failure", units[1]);
            row.put("claim", units[2]);
            long total = units[0] + units[1];
            // Share of pieces that stayed sold, on a 0–5 scale; "—" until something sold.
            row.put("gpa5", total == 0 ? "—" : BigDecimal.valueOf(units[0] * 5.0 / total).setScale(1, java.math.RoundingMode.HALF_UP).toPlainString());
            rows.add(row);
        });
        return Map.of("articleNumber", number, "rows", rows);
    }

    private String latestInspection(String number) {
        List<String> states = jdbc.queryForList("""
                SELECT e ->> 'state' FROM style_sections ss JOIN styles s ON s.id = ss.style_id,
                     jsonb_array_elements(CASE WHEN jsonb_typeof(ss.data) = 'array' THEN ss.data ELSE '[]'::jsonb END) e
                WHERE s.style_number = :n AND ss.section = 'inspections'
                ORDER BY e ->> 'date' DESC NULLS LAST LIMIT 1
                """, new MapSqlParameterSource("n", number), String.class);
        if (states.isEmpty() || states.getFirst() == null) return "None";
        String s = states.getFirst();
        return s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT);
    }

    /** Lowest offered price among the style's supplier quotes (0 when none). */
    private BigDecimal fob(String number) {
        BigDecimal v = jdbc.queryForObject("""
                SELECT COALESCE(min(NULLIF(e ->> 'offeredPrice', '')::numeric) FILTER (WHERE (e ->> 'offeredPrice') ~ '^[0-9.]+$'), 0)
                FROM style_sections ss JOIN styles s ON s.id = ss.style_id,
                     jsonb_array_elements(CASE WHEN jsonb_typeof(ss.data) = 'array' THEN ss.data ELSE '[]'::jsonb END) e
                WHERE s.style_number = :n AND ss.section = 'quotes'
                """, new MapSqlParameterSource("n", number), BigDecimal.class);
        return v == null ? BigDecimal.ZERO : v;
    }

    // ── product board ───────────────────────────────────────────────────

    private Map<String, Object> product(String number) {
        MapSqlParameterSource p = new MapSqlParameterSource("n", number);
        String po = jdbc.queryForList("""
                SELECT e ->> 'po' FROM style_sections ss JOIN styles s ON s.id = ss.style_id,
                     jsonb_array_elements(CASE WHEN jsonb_typeof(ss.data) = 'array' THEN ss.data ELSE '[]'::jsonb END) e
                WHERE s.style_number = :n AND ss.section = 'pos' AND COALESCE(e ->> 'po', '') <> ''
                ORDER BY e ->> 'targetDate' DESC NULLS LAST LIMIT 1
                """, p, String.class).stream().findFirst().orElse("—");
        Map<String, Object> head = jdbc.queryForList("""
                SELECT COALESCE(sp.name, s.supplier_id, '') AS supplier, s.promote_status, p.published_at,
                       COALESCE(p.data ->> 'fit', '') AS fit,
                       (SELECT count(*) FROM style_sections ss,
                               jsonb_array_elements(CASE WHEN jsonb_typeof(ss.data) = 'array' THEN ss.data ELSE '[]'::jsonb END) e
                        WHERE ss.style_id = s.id AND ss.section = 'issues') AS issues
                FROM styles s
                LEFT JOIN suppliers sp ON sp.id::text = s.supplier_id
                LEFT JOIN published_styles p ON p.style_number = s.style_number
                WHERE s.style_number = :n
                """, p).stream().findFirst().orElse(Map.of());
        BigDecimal fob = fob(number);
        Instant published = head.get("published_at") == null ? null : ((java.sql.Timestamp) head.get("published_at")).toInstant();
        long issues = head.get("issues") == null ? 0 : ((Number) head.get("issues")).longValue();
        String lifecycle = published != null && published.isAfter(Instant.now().minus(30, ChronoUnit.DAYS)) ? "New"
                : "Product Launched".equals(head.get("promote_status")) ? "Active" : "Phase Out";

        // One row per box SKU: stock where it is, and what that SKU sold in the shop.
        List<Map<String, Object>> rows = new ArrayList<>();
        jdbc.query("""
                SELECT b.code AS box, COALESCE(br.name, '') AS branch, bi.colorway, bi.size, bi.qty,
                       COALESCE((SELECT sum(i.unit_price * i.qty) FROM shop_order_items i JOIN shop_orders o ON o.number = i.order_number
                                 WHERE i.style_number = bi.style_number AND i.colorway = bi.colorway AND i.size = bi.size
                                   AND o.status NOT IN ('CANCELLED', 'RETURNED')), 0) AS revenue,
                       COALESCE((SELECT sum(i.qty) FROM shop_order_items i JOIN shop_orders o ON o.number = i.order_number
                                 WHERE i.style_number = bi.style_number AND i.colorway = bi.colorway AND i.size = bi.size
                                   AND o.status NOT IN ('CANCELLED', 'RETURNED')), 0) AS sold
                FROM box_items bi JOIN branch_boxes b ON b.id = bi.box_id LEFT JOIN branches br ON br.id = b.branch_id
                WHERE bi.style_number = :n ORDER BY br.name, b.code, bi.colorway, bi.size LIMIT 200
                """, p, rs -> {
            int qty = rs.getInt("qty");
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("location", rs.getString("box"));
            row.put("fit", blank((String) head.getOrDefault("fit", "")));
            row.put("size", rs.getString("size"));
            row.put("color", rs.getString("colorway"));
            row.put("issues", issues == 0 ? "None" : issues + " claim(s)");
            row.put("supplier", blank((String) head.getOrDefault("supplier", "")));
            row.put("consumingDuration", published == null ? "—" : ChronoUnit.DAYS.between(published, Instant.now()) + " Days");
            row.put("articleNr", number);
            row.put("deliveryCost", 0);
            row.put("branch", blank(rs.getString("branch")));
            row.put("revenue", rs.getBigDecimal("revenue"));
            row.put("totalCost", fob.multiply(rs.getBigDecimal("sold")));
            row.put("status", qty < 3 ? "Delayed" : "On Track");
            row.put("lifecycle", lifecycle);
            row.put("note", qty < 3 ? "Low stock (" + qty + " left)" : qty + " in stock");
            rows.add(row);
        });
        return Map.of("poNumber", po, "rows", rows);
    }

    // ── order pipeline ──────────────────────────────────────────────────

    private static final List<String> STAGES = List.of("address", "sample", "store", "package", "shipped", "central",
            "transport", "awb", "customer", "money", "return", "cost", "stow", "payBack");

    /** Latest web-shop orders (open first) with each fulfilment stage done / in progress / blocked / not started. */
    private List<Map<String, Object>> pipeline() {
        List<Map<String, Object>> rows = new ArrayList<>();
        jdbc.query("""
                SELECT o.number, o.status, o.payment_status, o.tracking_number, o.total, o.created_at,
                       COALESCE(o.shipping_address ->> 'city', '') AS city,
                       (SELECT string_agg(DISTINCT r.status, ',') FROM shop_order_returns r WHERE r.order_number = o.number) AS returns
                FROM shop_orders o
                ORDER BY (o.status IN ('DELIVERED', 'CANCELLED', 'RETURNED')), o.created_at DESC LIMIT 20
                """, new MapSqlParameterSource(), rs -> {
            String status = rs.getString("status");
            boolean cancelled = "CANCELLED".equals(status);
            int step = switch (status) {
                case "PLACED" -> 1;
                case "CONFIRMED" -> 2;
                case "PROCESSING" -> 3;
                case "SHIPPED" -> 4;
                case "DELIVERED", "RETURNED" -> 5;
                default -> 0;
            };
            Map<String, String> s = new LinkedHashMap<>();
            STAGES.forEach(k -> s.put(k, "idle"));
            s.put("address", "done");
            s.put("sample", "done");
            s.put("store", step >= 2 ? "done" : "progress");
            s.put("package", step >= 4 ? "done" : step == 3 ? "progress" : "idle");
            s.put("shipped", step >= 4 ? "done" : "idle");
            s.put("central", step >= 4 ? "done" : "idle");
            s.put("transport", step >= 5 ? "done" : step == 4 ? "progress" : "idle");
            s.put("awb", rs.getString("tracking_number") != null ? "done" : step == 4 ? "progress" : "idle");
            s.put("customer", step >= 5 ? "done" : "idle");
            String pay = rs.getString("payment_status");
            s.put("money", "PAID".equals(pay) ? "done" : "FAILED".equals(pay) ? "blocked" : step >= 5 ? "progress" : "idle");
            String returns = Objects.toString(rs.getString("returns"), "");
            if (!returns.isEmpty()) {
                boolean refunded = returns.contains("REFUNDED");
                s.put("return", refunded || returns.contains("RECEIVED") ? "done" : returns.equals("REJECTED") ? "blocked" : "progress");
                s.put("cost", refunded ? "done" : "idle");
                s.put("stow", refunded || returns.contains("RECEIVED") ? "done" : "idle");
                s.put("payBack", refunded ? "done" : returns.contains("RECEIVED") ? "progress" : "idle");
            }
            if (cancelled) {
                // Everything that had not happened when it was cancelled is blocked.
                s.replaceAll((k, v) -> "done".equals(v) ? v : "blocked");
            }
            BigDecimal total = rs.getBigDecimal("total");
            Map<String, Object> row = new LinkedHashMap<>(s);
            row.put("branch", blank(rs.getString("city")));
            row.put("date", SHORT.format(rs.getTimestamp("created_at").toInstant().atZone(zone)));
            row.put("dailyOrderList", rs.getString("number"));
            row.put("priority", total.compareTo(BigDecimal.valueOf(200)) >= 0 ? "Fast Track"
                    : total.compareTo(BigDecimal.valueOf(50)) < 0 ? "Low" : "Normal");
            rows.add(row);
        });
        return rows;
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? "—" : v;
    }
}
