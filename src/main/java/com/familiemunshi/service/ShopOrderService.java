package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.common.utils.Util;
import com.familiemunshi.http.dtos.requests.BranchBoxRequests.DeliveryRequest;
import com.familiemunshi.http.dtos.responses.BranchBoxResponses.DeliveryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Retail web-shop orders. Lines are priced on the server from the launched
 * style (price minus the colour's sale percent); a coupon is checked and
 * counted here. Cash on delivery is the only payment method until a payment
 * provider is connected.
 */
@Service
@RequiredArgsConstructor
public class ShopOrderService {

    // ── API records ─────────────────────────────────────────────────────

    public record Customer(String firstName, String lastName, String email, String phone) {
    }

    public record Address(String country, String city, String region, String area, String addressLine1,
                          String addressLine2, String zipCode, String company) {
    }

    public record LineInput(String slug, String color, String size, int qty) {
    }

    public record PlaceInput(Customer customer, Address shippingAddress, String paymentMethod, List<LineInput> items,
                             String couponCode, String note, String teamwearOrderNumber) {
    }

    public record Item(UUID id, String styleNumber, String slug, String title, String colorCode, String colorway, String colorLabel,
                       String size, String image, BigDecimal unitPrice, BigDecimal listPrice, int qty,
                       BigDecimal lineTotal, int returnedQty) {
    }

    public record Event(String kind, String value, String note, Instant createdAt) {
    }

    public record Return(UUID id, UUID itemId, String title, int qty, String reason, String status,
                         Instant createdAt, Instant updatedAt) {
    }

    public record Order(String number, String status, String paymentMethod, String paymentStatus, String currency,
                        BigDecimal subtotal, BigDecimal discount, BigDecimal shippingCost, BigDecimal total,
                        String couponCode, String note, String trackingNumber, String cancelReason,
                        String teamwearOrderNumber, Customer customer, Map<String, Object> shippingAddress,
                        int itemCount, List<Item> items, List<Event> events, List<Return> returns,
                        boolean canCancel, boolean canReturn, Instant createdAt, Instant updatedAt,
                        Instant deliveredAt) {
    }

    public record ReturnLine(UUID itemId, int qty) {
    }

    // ── rules ───────────────────────────────────────────────────────────

    public static final Set<String> PAYMENT_METHODS_AVAILABLE = Set.of("COD");
    private static final Set<String> CUSTOMER_CANCELLABLE = Set.of("PLACED", "CONFIRMED");
    private static final Duration RETURN_WINDOW = Duration.ofDays(14);
    private static final Map<String, Set<String>> NEXT = Map.of(
            "PLACED", Set.of("CONFIRMED", "PROCESSING", "SHIPPED", "DELIVERED", "CANCELLED"),
            "CONFIRMED", Set.of("PROCESSING", "SHIPPED", "DELIVERED", "CANCELLED"),
            "PROCESSING", Set.of("SHIPPED", "DELIVERED", "CANCELLED"),
            "SHIPPED", Set.of("DELIVERED", "CANCELLED"),
            "DELIVERED", Set.of("RETURNED"),
            "CANCELLED", Set.of(),
            "RETURNED", Set.of());
    private static final Map<String, Set<String>> RETURN_NEXT = Map.of(
            "REQUESTED", Set.of("APPROVED", "REJECTED"),
            "APPROVED", Set.of("RECEIVED", "REJECTED"),
            "RECEIVED", Set.of("REFUNDED"),
            "REJECTED", Set.of(),
            "REFUNDED", Set.of());
    private static final Set<String> PAYMENT_STATUSES = Set.of("PENDING", "PAID", "FAILED", "REFUNDED");

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final CouponService coupons;
    private final ObjectMapper objectMapper;
    private final PlmImageService plmImages;
    private final BranchBoxService boxes;

    // ── place ───────────────────────────────────────────────────────────

    @Transactional
    @SuppressWarnings("unchecked")
    public Order place(PlaceInput in, UUID customerId) {
        if (!PAYMENT_METHODS_AVAILABLE.contains(in.paymentMethod())) {
            throw new BadRequestException("paymentMethodUnavailable", in.paymentMethod());
        }
        Map<String, Map<String, Object>> bySlug = new HashMap<>();
        jdbc.query("SELECT style_number, data FROM published_styles", new MapSqlParameterSource(), rs -> {
            Map<String, Object> data = objectMapper.readValue(rs.getString("data"), MAP);
            data.put("number", rs.getString("style_number"));
            bySlug.put(String.valueOf(data.get("slug")), data);
        });

        List<Map<String, Object>> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (LineInput l : in.items()) {
            Map<String, Object> style = bySlug.get(l.slug());
            if (style == null) throw new BadRequestException("productUnavailable", l.slug());
            List<Map<String, Object>> colors = (List<Map<String, Object>>) style.getOrDefault("colors", List.of());
            Map<String, Object> color = colors.stream()
                    .filter(c -> l.color() == null || l.color().isBlank()
                            || l.color().equals(c.get("label")) || l.color().equals(c.get("code")))
                    .findFirst().orElseThrow(() -> new BadRequestException("productColorUnavailable", l.slug(), l.color()));
            List<String> sizes = ((List<Object>) style.getOrDefault("sizes", List.of())).stream().map(String::valueOf).toList();
            String size = l.size() == null ? "" : l.size().trim();
            if (!sizes.isEmpty() && !sizes.contains(size)) throw new BadRequestException("productSizeUnavailable", l.slug(), size);

            BigDecimal list = money(style.get("price"));
            double pct = Math.max(0, Math.min(100, number(color.get("discount"))));
            BigDecimal unit = list.multiply(BigDecimal.valueOf(100 - pct)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            List<Object> media = (List<Object>) color.getOrDefault("media", List.of());
            String image = media.stream().map(String::valueOf).filter(m -> !m.startsWith("video:")).findFirst().orElse("");

            Map<String, Object> line = new LinkedHashMap<>();
            line.put("style", style.get("number"));
            line.put("slug", l.slug());
            line.put("title", String.valueOf(style.getOrDefault("title", l.slug())));
            line.put("code", String.valueOf(color.getOrDefault("code", "")));
            line.put("label", String.valueOf(color.getOrDefault("label", "")));
            Object colorway = color.get("colorway");
            line.put("colorway", colorway == null || String.valueOf(colorway).isBlank()
                    ? String.valueOf(color.getOrDefault("code", "")) : String.valueOf(colorway));
            line.put("size", size);
            line.put("image", image);
            line.put("unit", unit);
            line.put("list", list);
            line.put("qty", l.qty());
            lines.add(line);
            subtotal = subtotal.add(unit.multiply(BigDecimal.valueOf(l.qty())));
        }

        BigDecimal discount = BigDecimal.ZERO;
        String couponCode = null;
        if (in.couponCode() != null && !in.couponCode().isBlank()) {
            CouponService.Applied applied = coupons.redeem(in.couponCode(), subtotal);
            discount = applied.discount();
            couponCode = applied.code();
        }
        BigDecimal shipping = BigDecimal.ZERO;
        BigDecimal total = subtotal.subtract(discount).add(shipping).max(BigDecimal.ZERO);

        String teamwear = blankToNull(in.teamwearOrderNumber());
        if (teamwear != null) {
            Integer ok = jdbc.queryForObject("SELECT count(*) FROM teamwear_orders WHERE number = :n AND lower(email) = :e",
                    new MapSqlParameterSource().addValue("n", teamwear).addValue("e", in.customer().email().trim().toLowerCase(Locale.ROOT)),
                    Integer.class);
            if (ok == null || ok == 0) teamwear = null;
        }

        String number = newNumber();
        Address a = in.shippingAddress();
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("country", trim(a.country()));
        address.put("city", trim(a.city()));
        address.put("region", trim(a.region()));
        address.put("area", trim(a.area()));
        address.put("addressLine1", trim(a.addressLine1()));
        address.put("addressLine2", trim(a.addressLine2()));
        address.put("zipCode", trim(a.zipCode()));
        address.put("company", trim(a.company()));

        jdbc.update("""
                INSERT INTO shop_orders (number, customer_id, email, phone, first_name, last_name, shipping_address,
                    payment_method, subtotal, discount, shipping_cost, total, coupon_code, note, teamwear_order_number)
                VALUES (:number, :customer, :email, :phone, :first, :last, CAST(:address AS jsonb),
                    :payment, :subtotal, :discount, :shipping, :total, :coupon, :note, :teamwear)
                """, new MapSqlParameterSource()
                .addValue("number", number).addValue("customer", customerId)
                .addValue("email", in.customer().email().trim()).addValue("phone", in.customer().phone().trim())
                .addValue("first", in.customer().firstName().trim()).addValue("last", in.customer().lastName().trim())
                .addValue("address", objectMapper.writeValueAsString(address))
                .addValue("payment", in.paymentMethod()).addValue("subtotal", subtotal).addValue("discount", discount)
                .addValue("shipping", shipping).addValue("total", total).addValue("coupon", couponCode)
                .addValue("note", blankToNull(in.note())).addValue("teamwear", teamwear));
        int pos = 0;
        for (Map<String, Object> l : lines) {
            jdbc.update("""
                    INSERT INTO shop_order_items (id, order_number, style_number, slug, title, color_code, colorway, color_label,
                        size, image, unit_price, list_price, qty, position)
                    VALUES (:id, :order, :style, :slug, :title, :code, :colorway, :label, :size, :image, :unit, :list, :qty, :pos)
                    """, new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID()).addValue("order", number).addValue("style", l.get("style"))
                    .addValue("slug", l.get("slug")).addValue("title", clip((String) l.get("title"), 300))
                    .addValue("code", clip((String) l.get("code"), 60)).addValue("colorway", clip((String) l.get("colorway"), 60)).addValue("label", clip((String) l.get("label"), 200))
                    .addValue("size", clip((String) l.get("size"), 40)).addValue("image", clip((String) l.get("image"), 2000))
                    .addValue("unit", l.get("unit")).addValue("list", l.get("list")).addValue("qty", l.get("qty"))
                    .addValue("pos", pos++));
        }
        event(number, "STATUS", "PLACED", null, customerId);
        return get(number);
    }

    // ── read ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Order get(String number) {
        Map<String, Object> row = jdbc.queryForList("SELECT * FROM shop_orders WHERE number = :n",
                        new MapSqlParameterSource("n", number)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("shopOrderNotFound", number));
        return toOrder(row, true);
    }

    @Transactional(readOnly = true)
    public Order mine(UUID customerId, String number) {
        Order o = get(number);
        Integer owned = jdbc.queryForObject("SELECT count(*) FROM shop_orders WHERE number = :n AND customer_id = :c",
                new MapSqlParameterSource().addValue("n", number).addValue("c", customerId), Integer.class);
        if (owned == null || owned == 0) throw new ResourceNotFoundException("shopOrderNotFound", number);
        return o;
    }

    @Transactional(readOnly = true)
    public List<Order> mine(UUID customerId) {
        return jdbc.queryForList("SELECT * FROM shop_orders WHERE customer_id = :c ORDER BY created_at DESC LIMIT 500",
                new MapSqlParameterSource("c", customerId)).stream().map(r -> toOrder(r, true)).toList();
    }

    /** Guest access: number + the e-mail the order was placed with. */
    @Transactional(readOnly = true)
    public Order lookup(String number, String email) {
        Order o = get(number);
        if (!o.customer().email().equalsIgnoreCase(email == null ? "" : email.trim())) {
            throw new ResourceNotFoundException("shopOrderNotFound", number);
        }
        return o;
    }

    @Transactional(readOnly = true)
    public Page<Order> page(int page, int size, String search, String status, String paymentStatus) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (search != null && !search.isBlank()) {
            where.append(" AND (o.number ILIKE :q ESCAPE '!' OR o.email ILIKE :q ESCAPE '!' OR o.phone ILIKE :q ESCAPE '!'"
                    + " OR (o.first_name || ' ' || o.last_name) ILIKE :q ESCAPE '!')");
            p.addValue("q", Util.toSearchPattern(search));
        }
        if (status != null && NEXT.containsKey(status)) {
            where.append(" AND o.status = :status");
            p.addValue("status", status);
        }
        if (paymentStatus != null && PAYMENT_STATUSES.contains(paymentStatus)) {
            where.append(" AND o.payment_status = :pay");
            p.addValue("pay", paymentStatus);
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM shop_orders o" + where, p, Long.class);
        p.addValue("limit", size).addValue("offset", (long) (page - 1) * size);
        List<Order> rows = jdbc.queryForList("SELECT o.* FROM shop_orders o" + where
                        + " ORDER BY o.created_at DESC, o.number LIMIT :limit OFFSET :offset", p)
                .stream().map(r -> toOrder(r, false)).toList();
        return new PageImpl<>(rows, PageRequest.of(page - 1, size), total == null ? 0 : total);
    }

    /** Return requests across all orders (admin), newest first; optional status. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> returns(String status) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        String where = "";
        if (status != null && RETURN_NEXT.containsKey(status)) {
            where = " WHERE r.status = :status";
            p.addValue("status", status);
        }
        return jdbc.queryForList("""
                SELECT r.id, r.order_number AS "orderNumber", r.item_id AS "itemId", i.title, i.size, i.color_label AS "colorLabel",
                       r.qty, r.reason, r.status, r.created_at AS "createdAt", r.updated_at AS "updatedAt",
                       o.first_name || ' ' || o.last_name AS "customerName", o.email
                FROM shop_order_returns r
                JOIN shop_order_items i ON i.id = r.item_id
                JOIN shop_orders o ON o.number = r.order_number""" + where + " ORDER BY r.created_at DESC LIMIT 1000", p);
    }

    // ── customer actions ────────────────────────────────────────────────

    @Transactional
    public Order cancelByCustomer(String number, UUID customerId, String email, String reason) {
        Order o = customerId != null ? mine(customerId, number) : lookup(number, email);
        if (!CUSTOMER_CANCELLABLE.contains(o.status())) throw new BadRequestException("shopOrderNotCancellable", o.status());
        setStatus(number, "CANCELLED", blankToNull(reason), customerId, true);
        return get(number);
    }

    @Transactional
    public Order requestReturn(String number, UUID customerId, List<ReturnLine> lines, String reason) {
        Order o = mine(customerId, number);
        if (!o.canReturn()) throw new BadRequestException("shopOrderNotReturnable");
        Map<UUID, Item> items = new HashMap<>();
        o.items().forEach(i -> items.put(i.id(), i));
        for (ReturnLine l : lines) {
            Item item = items.get(l.itemId());
            if (item == null) throw new BadRequestException("shopOrderItemNotFound", l.itemId());
            if (l.qty() < 1 || l.qty() > item.qty() - item.returnedQty()) {
                throw new BadRequestException("shopOrderReturnQty", item.title());
            }
        }
        for (ReturnLine l : lines) {
            jdbc.update("""
                    INSERT INTO shop_order_returns (id, order_number, item_id, qty, reason)
                    VALUES (:id, :order, :item, :qty, :reason)
                    """, new MapSqlParameterSource()
                    .addValue("id", UUID.randomUUID()).addValue("order", number).addValue("item", l.itemId())
                    .addValue("qty", l.qty()).addValue("reason", reason.trim()));
        }
        event(number, "RETURN", "REQUESTED", reason.trim(), customerId);
        return get(number);
    }

    // ── admin actions ───────────────────────────────────────────────────

    @Transactional
    public Order updateStatus(String number, String status, String note, String trackingNumber, UUID actor) {
        Order o = get(number);
        if (trackingNumber != null) {
            jdbc.update("UPDATE shop_orders SET tracking_number = :t, updated_at = now() WHERE number = :n",
                    new MapSqlParameterSource().addValue("t", blankToNull(trackingNumber)).addValue("n", number));
        }
        if (status != null && !status.equals(o.status())) {
            if (!NEXT.getOrDefault(o.status(), Set.of()).contains(status)) {
                throw new BadRequestException("shopOrderStatusChange", o.status(), status);
            }
            setStatus(number, status, blankToNull(note), actor, false);
            if ("DELIVERED".equals(status)) takeStock(o, actor);
        } else if (note != null && !note.isBlank()) {
            event(number, "NOTE", o.status(), note.trim(), actor);
        }
        return get(number);
    }

    @Transactional
    public Order updatePayment(String number, String paymentStatus, String note, UUID actor) {
        Order o = get(number);
        if (!PAYMENT_STATUSES.contains(paymentStatus)) throw new BadRequestException("invalidPaymentStatus", paymentStatus);
        if (!paymentStatus.equals(o.paymentStatus())) {
            jdbc.update("UPDATE shop_orders SET payment_status = :s, updated_at = now() WHERE number = :n",
                    new MapSqlParameterSource().addValue("s", paymentStatus).addValue("n", number));
            event(number, "PAYMENT", paymentStatus, blankToNull(note), actor);
        }
        return get(number);
    }

    @Transactional
    public Order updateReturn(UUID returnId, String status, UUID actor) {
        Map<String, Object> r = jdbc.queryForList("SELECT order_number, status FROM shop_order_returns WHERE id = :id",
                        new MapSqlParameterSource("id", returnId)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("shopOrderReturnNotFound", returnId));
        String current = (String) r.get("status");
        String number = (String) r.get("order_number");
        if (!RETURN_NEXT.getOrDefault(current, Set.of()).contains(status)) {
            throw new BadRequestException("shopOrderReturnStatusChange", current, status);
        }
        jdbc.update("UPDATE shop_order_returns SET status = :s, updated_at = now() WHERE id = :id",
                new MapSqlParameterSource().addValue("s", status).addValue("id", returnId));
        event(number, "RETURN", status, null, actor);
        return get(number);
    }

    // ── helpers ─────────────────────────────────────────────────────────

    /**
     * Delivered: the pieces leave the branches' boxes (fullest first), so the
     * styles' store quantity drops at once. What no box holds is noted.
     */
    private void takeStock(Order o, UUID actor) {
        int taken = 0, shortQty = 0;
        for (Item i : o.items()) {
            if (i.colorway().isBlank() || i.size().isBlank()) {
                shortQty += i.qty();
                continue;
            }
            DeliveryResponse d = boxes.deliver(new DeliveryRequest(i.styleNumber(), i.colorway(), i.size(), i.qty(), o.number()), actor);
            taken += d.taken();
            shortQty += d.shortQty();
        }
        event(o.number(), "NOTE", "DELIVERED", shortQty == 0
                ? "Stock: " + taken + " piece(s) taken from the boxes"
                : "Stock: " + taken + " piece(s) taken, " + shortQty + " not found in any box", actor);
    }

    private void setStatus(String number, String status, String note, UUID actor, boolean byCustomer) {
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("s", status).addValue("n", number);
        String extra = "";
        if ("CANCELLED".equals(status)) {
            extra = ", cancel_reason = :reason";
            p.addValue("reason", note == null ? (byCustomer ? "Cancelled by customer" : null) : clip(note, 500));
        }
        if ("DELIVERED".equals(status)) extra += ", delivered_at = now()";
        jdbc.update("UPDATE shop_orders SET status = :s, updated_at = now()" + extra + " WHERE number = :n", p);
        event(number, "STATUS", status, note, actor);
    }

    private void event(String number, String kind, String value, String note, UUID actor) {
        jdbc.update("""
                INSERT INTO shop_order_events (id, order_number, kind, value, note, actor_id)
                VALUES (:id, :n, :kind, :value, :note, :actor)
                """, new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID()).addValue("n", number).addValue("kind", kind).addValue("value", value)
                .addValue("note", note == null ? null : clip(note, 1000)).addValue("actor", actor));
    }

    private Order toOrder(Map<String, Object> r, boolean full) {
        String number = (String) r.get("number");
        MapSqlParameterSource p = new MapSqlParameterSource("n", number);
        Map<UUID, Integer> returned = new HashMap<>();
        List<Return> returns = full ? jdbc.query("""
                SELECT r.*, i.title FROM shop_order_returns r JOIN shop_order_items i ON i.id = r.item_id
                WHERE r.order_number = :n ORDER BY r.created_at
                """, p, (rs, i) -> new Return(rs.getObject("id", UUID.class), rs.getObject("item_id", UUID.class),
                rs.getString("title"), rs.getInt("qty"), rs.getString("reason"), rs.getString("status"),
                rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("updated_at").toInstant())) : List.of();
        returns.stream().filter(x -> !"REJECTED".equals(x.status())).forEach(x -> returned.merge(x.itemId(), x.qty(), Integer::sum));

        List<Item> items = jdbc.query("SELECT * FROM shop_order_items WHERE order_number = :n ORDER BY position", p,
                (rs, i) -> {
                    UUID id = rs.getObject("id", UUID.class);
                    BigDecimal unit = rs.getBigDecimal("unit_price");
                    int qty = rs.getInt("qty");
                    return new Item(id, rs.getString("style_number"), rs.getString("slug"), rs.getString("title"),
                            rs.getString("color_code"), rs.getString("colorway"), rs.getString("color_label"), rs.getString("size"),
                            imageUrl(rs.getString("image")), unit, rs.getBigDecimal("list_price"), qty,
                            unit.multiply(BigDecimal.valueOf(qty)), returned.getOrDefault(id, 0));
                });
        List<Event> events = full ? jdbc.query("SELECT * FROM shop_order_events WHERE order_number = :n ORDER BY created_at, id", p,
                (rs, i) -> new Event(rs.getString("kind"), rs.getString("value"), rs.getString("note"),
                        rs.getTimestamp("created_at").toInstant())) : List.of();

        String status = (String) r.get("status");
        Instant delivered = r.get("delivered_at") == null ? null : ((java.sql.Timestamp) r.get("delivered_at")).toInstant();
        boolean canReturn = "DELIVERED".equals(status) && delivered != null
                && delivered.plus(RETURN_WINDOW).isAfter(Instant.now())
                && items.stream().anyMatch(i -> i.qty() > i.returnedQty());
        Map<String, Object> address = objectMapper.readValue(String.valueOf(r.get("shipping_address")), MAP);
        return new Order(number, status, (String) r.get("payment_method"), (String) r.get("payment_status"),
                (String) r.get("currency"), (BigDecimal) r.get("subtotal"), (BigDecimal) r.get("discount"),
                (BigDecimal) r.get("shipping_cost"), (BigDecimal) r.get("total"), (String) r.get("coupon_code"),
                (String) r.get("note"), (String) r.get("tracking_number"), (String) r.get("cancel_reason"),
                (String) r.get("teamwear_order_number"),
                new Customer((String) r.get("first_name"), (String) r.get("last_name"), (String) r.get("email"), (String) r.get("phone")),
                address, items.stream().mapToInt(Item::qty).sum(), items, events, returns,
                CUSTOMER_CANCELLABLE.contains(status), canReturn,
                ((java.sql.Timestamp) r.get("created_at")).toInstant(), ((java.sql.Timestamp) r.get("updated_at")).toInstant(),
                delivered);
    }

    /** Stored line pictures may be PLM image keys (from published styles): give a fresh URL. */
    private String imageUrl(String value) {
        if (value == null || value.isBlank()) return "";
        if (value.startsWith(PlmImageService.TREE_KEY_PREFIX)) return plmImages.url(value.substring(PlmImageService.TREE_KEY_PREFIX.length()));
        return value;
    }

    private String newNumber() {
        String number;
        do {
            StringBuilder sb = new StringBuilder("FM-");
            for (int i = 0; i < 10; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            number = sb.toString();
        } while (Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM shop_orders WHERE number = :n)",
                new MapSqlParameterSource("n", number), Boolean.class)));
        return number;
    }

    private static BigDecimal money(Object v) {
        return BigDecimal.valueOf(number(v)).setScale(2, RoundingMode.HALF_UP);
    }

    private static double number(Object v) {
        if (v instanceof Number n) return n.doubleValue();
        try {
            return v == null ? 0 : Double.parseDouble(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String trim(String v) {
        return v == null ? "" : v.trim();
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String clip(String v, int max) {
        return v == null ? "" : v.length() > max ? v.substring(0, max) : v;
    }
}
