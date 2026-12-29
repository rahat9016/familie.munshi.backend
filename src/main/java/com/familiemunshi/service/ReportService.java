package com.familiemunshi.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.TextStyle;
import java.time.temporal.IsoFields;
import java.util.*;

/**
 * Read-only figures for the admin dashboard and Town Hall, computed from the
 * data the system holds: Custom-Teamwear orders (sales), styles, published
 * styles and branch stock. An order counts as sold while PLACED; it is
 * "completed" once its target date has passed, otherwise "pending".
 * Amounts are gross (VAT included); VAT is derived with {@code reports.vat-rate}.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final String[] COLORS = {"#009dab", "#6366f1", "#f59e0b", "#10b981", "#ef4444", "#8b5cf6"};

    /**
     * Per-order totals over Custom-Teamwear and web-shop orders: one row per
     * order with its gross amount. {@code status} is PLACED for orders that
     * count as sales and CANCELLED for the rest (cancelled or returned shop
     * orders); {@code raw_status} keeps the order's own status. "Completed"
     * means past its target date (teamwear) or paid (shop).
     */
    private static final String ORDER_TOTALS = """
            SELECT * FROM (
                SELECT o.number, o.status, o.status AS raw_status, 'TEAMWEAR' AS source, o.email, o.created_at,
                       COALESCE(to_char(o.target_date, 'YYYY-MM-DD'), '') AS target_date,
                       COALESCE(o.customer ->> 'name', '') AS customer_name,
                       COALESCE(NULLIF(trim(o.customer ->> 'warehouseLocation'), ''), '') AS zone, false AS paid,
                       COALESCE((SELECT sum((l ->> 'qty')::numeric * (l ->> 'price')::numeric)
                                 FROM jsonb_array_elements(o.lines) l), 0) AS amount
                FROM teamwear_orders o
                UNION ALL
                SELECT s.number, CASE WHEN s.status IN ('CANCELLED', 'RETURNED') THEN 'CANCELLED' ELSE 'PLACED' END,
                       s.status, 'SHOP', s.email, s.created_at, '', trim(s.first_name || ' ' || s.last_name),
                       COALESCE(s.shipping_address ->> 'city', ''), s.payment_status = 'PAID', s.total
                FROM shop_orders s
            ) o
            """;

    /** Open = still to be paid: teamwear before its target date, shop orders not yet paid. */
    private static final String OPEN = """
             status = 'PLACED' AND ((source = 'TEAMWEAR' AND (target_date = '' OR target_date >= :today))
                                    OR (source = 'SHOP' AND NOT paid))
            """;

    private static final String COMPLETED = """
             (source = 'TEAMWEAR' AND target_date <> '' AND target_date < :today) OR (source = 'SHOP' AND paid)
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock clock = Clock.systemDefaultZone();

    @Value("${reports.vat-rate:0.19}")
    private BigDecimal vatRate;

    // ------------------------------------------------------------------ dashboard

    public List<Map<String, Object>> dashboardStats() {
        LocalDate today = LocalDate.now(clock);
        LocalDate monthStart = today.withDayOfMonth(1);
        Period cur = period(monthStart, monthStart.plusMonths(1));
        Period prev = period(monthStart.minusMonths(1), monthStart);
        MapSqlParameterSource todayParam = new MapSqlParameterSource("today", today.toString());
        BigDecimal pending = jdbc.queryForObject("SELECT COALESCE(sum(amount), 0) FROM (" + ORDER_TOTALS + ") t WHERE" + OPEN,
                todayParam, BigDecimal.class);
        long pendingOrders = jdbc.queryForObject("SELECT count(*) FROM (" + ORDER_TOTALS + ") t WHERE" + OPEN,
                todayParam, Long.class);
        return List.of(
                stat("total-sales", money(cur.sales), change(cur.sales, prev.sales)),
                stat("total-orders", count(cur.orders), change(BigDecimal.valueOf(cur.orders), BigDecimal.valueOf(prev.orders))),
                stat("total-customers", count(cur.customers),
                        change(BigDecimal.valueOf(cur.customers), BigDecimal.valueOf(prev.customers))),
                Map.of("key", "pending-payments", "value", money(pending), "change", pendingOrders + " open",
                        "isPositive", true));
    }

    /** Last {@code months} months, oldest first. */
    public Map<String, Object> revenue(int months) {
        int n = Math.clamp(months, 1, 36);
        LocalDate first = LocalDate.now(clock).withDayOfMonth(1).minusMonths(n - 1L);
        Map<String, BigDecimal[]> byMonth = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) byMonth.put(first.plusMonths(i).toString().substring(0, 7), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        jdbc.query("SELECT to_char(created_at, 'YYYY-MM') AS m, sum(amount) AS revenue, count(*) AS orders FROM (" + ORDER_TOTALS + """
                ) t WHERE status = 'PLACED' AND created_at >= :from GROUP BY 1
                """, new MapSqlParameterSource("from", start(first)), rs -> {
            BigDecimal[] slot = byMonth.get(rs.getString("m"));
            if (slot != null) {
                slot[0] = rs.getBigDecimal("revenue");
                slot[1] = BigDecimal.valueOf(rs.getLong("orders"));
            }
        });
        List<Map<String, Object>> points = new ArrayList<>();
        byMonth.forEach((m, v) -> points.add(Map.of(
                "month", YearMonth.parse(m).getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                "revenue", v[0].setScale(2, RoundingMode.HALF_UP), "orders", v[1].longValue())));
        BigDecimal last = byMonth.values().stream().reduce((a, b) -> b).map(v -> v[0]).orElse(BigDecimal.ZERO);
        BigDecimal before = n > 1 ? new ArrayList<>(byMonth.values()).get(n - 2)[0] : BigDecimal.ZERO;
        return Map.of("points", points, "totalMonths", n, "growthPercent", change(last, before));
    }

    public List<Map<String, Object>> bestSelling(int limit) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT name, sum(qty) AS sold, sum(revenue) AS revenue FROM (
                    SELECT COALESCE(NULLIF(l ->> 'title', ''), l ->> 'articleId') AS name,
                           (l ->> 'qty')::numeric AS qty, (l ->> 'qty')::numeric * (l ->> 'price')::numeric AS revenue
                    FROM teamwear_orders o, jsonb_array_elements(o.lines) l
                    WHERE o.status = 'PLACED'
                    UNION ALL
                    SELECT COALESCE(NULLIF(i.title, ''), i.style_number), i.qty::numeric, i.unit_price * i.qty
                    FROM shop_order_items i JOIN shop_orders s ON s.number = i.order_number
                    WHERE s.status NOT IN ('CANCELLED', 'RETURNED')
                ) x
                GROUP BY 1 ORDER BY sold DESC, name LIMIT :limit
                """, new MapSqlParameterSource("limit", Math.clamp(limit, 1, 50)));
        BigDecimal top = rows.isEmpty() ? BigDecimal.ONE : (BigDecimal) rows.getFirst().get("sold");
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> r = rows.get(i);
            BigDecimal sold = (BigDecimal) r.get("sold");
            out.add(Map.of("rank", i + 1, "name", r.get("name"), "sold", sold.longValue(),
                    "revenue", money((BigDecimal) r.get("revenue")),
                    "percent", top.signum() == 0 ? 0 : sold.multiply(BigDecimal.valueOf(100)).divide(top, 0, RoundingMode.HALF_UP).intValue(),
                    "color", COLORS[i % COLORS.length]));
        }
        return out;
    }

    public List<Map<String, Object>> recentOrders(int limit) {
        String today = LocalDate.now(clock).toString();
        return jdbc.query(ORDER_TOTALS + " ORDER BY o.created_at DESC LIMIT :limit",
                new MapSqlParameterSource("limit", Math.clamp(limit, 1, 50)), (rs, i) -> {
                    String status = rs.getString("status");
                    String raw = rs.getString("raw_status");
                    String target = rs.getString("target_date");
                    String label = "CANCELLED".equals(status) ? ("RETURNED".equals(raw) ? "Returned" : "Cancelled")
                            : "SHOP".equals(rs.getString("source"))
                            ? ("DELIVERED".equals(raw) ? "Completed" : "Processing")
                            : !target.isEmpty() && target.compareTo(today) < 0 ? "Completed" : "Processing";
                    String name = rs.getString("customer_name");
                    return Map.<String, Object>of("id", rs.getString("number"),
                            "customer", name.isBlank() ? rs.getString("email") : name,
                            "date", rs.getTimestamp("created_at").toInstant().atZone(clock.getZone()).toLocalDate()
                                    .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                            "amount", money(rs.getBigDecimal("amount")), "status", label);
                });
    }

    // ------------------------------------------------------------------ town hall

    /** Summary, quarters, weekly sales and the notice board for one year. */
    public Map<String, Object> townHall(Integer year, int weeks) {
        LocalDate today = LocalDate.now(clock);
        int y = year == null ? today.getYear() : year;
        String todayIso = today.toString();
        List<Map<String, Object>> quarters = new ArrayList<>();
        BigDecimal yearSales = BigDecimal.ZERO;
        for (int q = 1; q <= 4; q++) {
            LocalDate from = LocalDate.of(y, 3 * q - 2, 1);
            Map<String, Object> row = jdbc.queryForMap("SELECT COALESCE(sum(amount), 0) AS sales, count(*) AS orders, "
                    + "count(DISTINCT lower(email)) AS customers, "
                    + "COALESCE(sum(amount) FILTER (WHERE" + COMPLETED + "), 0) AS completed "
                    + "FROM (" + ORDER_TOTALS + ") t WHERE status = 'PLACED' AND created_at >= :from AND created_at < :to",
                    new MapSqlParameterSource("from", start(from)).addValue("to", start(from.plusMonths(3))).addValue("today", todayIso));
            BigDecimal sales = (BigDecimal) row.get("sales");
            BigDecimal completed = (BigDecimal) row.get("completed");
            yearSales = yearSales.add(sales);
            quarters.add(Map.of("quarter", "Q" + q, "totalSales", sales, "totalOrderNumber", row.get("orders"),
                    "totalCustomer", row.get("customers"), "locationZone", topZone(from, from.plusMonths(3)),
                    "completedPayment", completed, "pendingPayment", sales.subtract(completed), "taxAmount", vatOf(sales)));
        }
        Map<String, Object> summary = Map.of("year", y, "month", String.format("%02d", today.getMonthValue()),
                "netRevenue", yearSales.subtract(vatOf(yearSales)),
                // No cost data is recorded yet, so profit is revenue net of VAT.
                "netProfit", yearSales.subtract(vatOf(yearSales)));
        return Map.of("summary", summary, "quarters", quarters, "magicBoard", weekly(Math.clamp(weeks, 1, 26)),
                "noticeBoard", noticeBoard(y));
    }

    private List<Map<String, Object>> weekly(int weeks) {
        LocalDate monday = LocalDate.now(clock).with(DayOfWeek.MONDAY).minusWeeks(weeks - 1L);
        Map<LocalDate, BigDecimal> sales = new LinkedHashMap<>();
        for (int i = 0; i < weeks; i++) sales.put(monday.plusWeeks(i), BigDecimal.ZERO);
        jdbc.query("SELECT date_trunc('week', created_at)::date AS w, sum(amount) AS s FROM (" + ORDER_TOTALS
                + ") t WHERE status = 'PLACED' AND created_at >= :from GROUP BY 1",
                new MapSqlParameterSource("from", start(monday)),
                rs -> {
                    LocalDate w = rs.getDate("w").toLocalDate();
                    BigDecimal s = rs.getBigDecimal("s");
                    if (sales.containsKey(w)) sales.put(w, s);
                });
        List<Map<String, Object>> rows = new ArrayList<>();
        sales.forEach((w, s) -> rows.add(Map.of("week", String.format("KW %02d", w.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)),
                "weeklySales", s, "fixedCost", 0, "overheadCost", 0, "maintenanceCost", 0, "deliveryCost", 0,
                "netCost", 0, "weeklyProfit", s.subtract(vatOf(s)))));
        return rows;
    }

    private List<Map<String, Object>> noticeBoard(int year) {
        MapSqlParameterSource p = new MapSqlParameterSource("from", start(LocalDate.of(year, 1, 1)))
                .addValue("to", start(LocalDate.of(year + 1, 1, 1)));
        Map<String, Object> orders = jdbc.queryForMap("""
                SELECT count(*) FILTER (WHERE status = 'PLACED') AS ok, count(*) FILTER (WHERE status = 'CANCELLED') AS ko
                FROM teamwear_orders WHERE created_at >= :from AND created_at < :to
                """, p);
        Map<String, Object> shop = jdbc.queryForMap("""
                SELECT count(*) FILTER (WHERE status = 'DELIVERED') AS ok,
                       count(*) FILTER (WHERE status IN ('CANCELLED', 'RETURNED')) AS ko
                FROM shop_orders WHERE created_at >= :from AND created_at < :to
                """, p);
        Map<String, Object> styles = jdbc.queryForMap("""
                SELECT count(p.style_number) AS ok, count(*) - count(p.style_number) AS ko
                FROM styles s LEFT JOIN published_styles p ON p.style_number = s.style_number
                WHERE s.created_at >= :from AND s.created_at < :to
                """, p);
        Map<String, Object> moves = jdbc.queryForMap("""
                SELECT count(*) FILTER (WHERE qty > 0) AS ok, count(*) FILTER (WHERE qty < 0) AS ko
                FROM stock_moves WHERE moved_at >= :from AND moved_at < :to
                """, p);
        return List.of(
                Map.of("monthly", "Teamwear Order (placed / cancelled)", "success", orders.get("ok"), "failure", orders.get("ko")),
                Map.of("monthly", "Shop Order (delivered / cancelled or returned)", "success", shop.get("ok"), "failure", shop.get("ko")),
                Map.of("monthly", "Styles (published / not published)", "success", styles.get("ok"), "failure", styles.get("ko")),
                Map.of("monthly", "Stock Moves (in / out)", "success", moves.get("ok"), "failure", moves.get("ko")));
    }

    // ------------------------------------------------------------------ helpers

    private record Period(BigDecimal sales, long orders, long customers) {
    }

    private Period period(LocalDate from, LocalDate to) {
        Map<String, Object> r = jdbc.queryForMap("SELECT COALESCE(sum(amount), 0) AS sales, count(*) AS orders, "
                + "count(DISTINCT lower(email)) AS customers FROM (" + ORDER_TOTALS
                + ") t WHERE status = 'PLACED' AND created_at >= :from AND created_at < :to",
                new MapSqlParameterSource("from", start(from)).addValue("to", start(to)));
        return new Period((BigDecimal) r.get("sales"), ((Number) r.get("orders")).longValue(),
                ((Number) r.get("customers")).longValue());
    }

    /** Most frequent warehouse location (teamwear) or shipping city (shop) in the period; "—" when none. */
    private String topZone(LocalDate from, LocalDate to) {
        List<String> zones = jdbc.queryForList("SELECT zone FROM (" + ORDER_TOTALS + """
                ) t WHERE status = 'PLACED' AND zone <> '' AND created_at >= :from AND created_at < :to
                GROUP BY 1 ORDER BY count(*) DESC, 1 LIMIT 1
                """, new MapSqlParameterSource("from", start(from)).addValue("to", start(to)), String.class);
        return zones.isEmpty() ? "—" : zones.getFirst();
    }

    private BigDecimal vatOf(BigDecimal gross) {
        return gross.multiply(vatRate).divide(BigDecimal.ONE.add(vatRate), 2, RoundingMode.HALF_UP);
    }

    private OffsetDateTime start(LocalDate day) {
        return day.atStartOfDay(clock.getZone()).toOffsetDateTime();
    }

    private static Map<String, Object> stat(String key, String value, String change) {
        return Map.of("key", key, "value", value, "change", change, "isPositive", !change.startsWith("-"));
    }

    private static String change(BigDecimal now, BigDecimal before) {
        if (before.signum() == 0) return now.signum() == 0 ? "0%" : "+100%";
        BigDecimal pct = now.subtract(before).multiply(BigDecimal.valueOf(100)).divide(before, 1, RoundingMode.HALF_UP);
        return (pct.signum() >= 0 ? "+" : "") + pct.stripTrailingZeros().toPlainString() + "%";
    }

    private static String money(BigDecimal v) {
        NumberFormat f = NumberFormat.getCurrencyInstance(Locale.GERMANY);
        return f.format(v);
    }

    private static String count(long v) {
        return NumberFormat.getIntegerInstance(Locale.GERMANY).format(v);
    }
}
