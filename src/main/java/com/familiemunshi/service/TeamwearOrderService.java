package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.http.dtos.requests.CommerceRequests.*;
import com.familiemunshi.jpa.daos.TeamwearOrderDao;
import com.familiemunshi.jpa.repositories.StyleRepository;
import com.familiemunshi.jpa.repositories.TeamwearOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.security.SecureRandom;
import java.util.*;

/**
 * Website Custom-Teamwear orders. Each order keeps one Supplier PO per style
 * (style section "pos") in step: created on the first order, quantities follow
 * the order, a cancelled order marks the PO cancelled (the team removes it).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class TeamwearOrderService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TeamwearOrderRepository orders;
    private final StyleRepository styles;
    private final StyleService styleService;

    public Map<String, Object> place(TeamwearOrderRequest r, UUID customerId) {
        r.lines().forEach(l -> {
            if (!styles.existsByStyleNumber(l.articleId())) throw new BadRequestException("styleNotFound", l.articleId());
        });
        TeamwearOrderDao dao = TeamwearOrderDao.builder()
                .number(newNumber())
                .customerId(customerId)
                .email(r.customer().email().trim())
                .targetDate(parseTargetDate(r.targetDate()))
                .customer(customerMap(r.customer()))
                .lines(r.lines().stream().map(TeamwearOrderService::lineMap).toList())
                .build();
        orders.saveAndFlush(dao);
        sync(dao, stylesOf(dao));
        return toResponse(dao);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> lookup(List<OrderRef> refs) {
        return refs.stream()
                .map(ref -> orders.findById(ref.number()).filter(o -> o.getEmail().equalsIgnoreCase(ref.email().trim())))
                .flatMap(Optional::stream).map(TeamwearOrderService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> mine(UUID customerId) {
        return orders.findAllByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(TeamwearOrderService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> all() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(TeamwearOrderService::toResponse).toList();
    }

    /** Customer cancels: proven by the email the order was placed with, or by being its signed-in customer. */
    public Map<String, Object> cancel(String number, String email, UUID customerId) {
        TeamwearOrderDao dao = orders.findById(number)
                .filter(o -> (email != null && o.getEmail().equalsIgnoreCase(email.trim()))
                        || (customerId != null && customerId.equals(o.getCustomerId())))
                .orElseThrow(() -> new ResourceNotFoundException("teamwearOrderNotFound", number));
        if (!"CANCELLED".equals(dao.getStatus())) {
            dao.setStatus("CANCELLED");
            orders.saveAndFlush(dao);
            sync(dao, stylesOf(dao));
        }
        return toResponse(dao);
    }

    // ------------------------------------------------------------------ PO sync

    private void sync(TeamwearOrderDao order, Set<String> styleNumbers) {
        styleNumbers.forEach(style -> styleService.mutateSection(style, "pos", data -> syncPos(order, style, data)));
    }

    @SuppressWarnings("unchecked")
    private static Object syncPos(TeamwearOrderDao order, String style, Object data) {
        List<Map<String, Object>> pos = data instanceof List<?> list
                ? new ArrayList<>((List<Map<String, Object>>) list) : new ArrayList<>();
        Map<String, Integer> lines = new LinkedHashMap<>();
        order.getLines().stream().filter(l -> style.equals(l.get("articleId"))).forEach(l ->
                lines.merge(l.get("colorway") + "|" + l.get("size"), ((Number) l.get("qty")).intValue(), Integer::sum));
        int total = lines.values().stream().mapToInt(Integer::intValue).sum();
        boolean cancelled = "CANCELLED".equals(order.getStatus());

        for (int i = 0; i < pos.size(); i++) {
            if (order.getNumber().equals(pos.get(i).get("orderNumber"))) {
                Map<String, Object> po = new LinkedHashMap<>(pos.get(i));
                po.put("lines", lines);
                po.put("orderQty", total);
                po.put("cancelled", cancelled);
                pos.set(i, po);
                return pos;
            }
        }
        if (cancelled || total == 0) return data;

        Map<String, Object> customer = order.getCustomer();
        Map<String, Object> po = new LinkedHashMap<>();
        po.put("id", "po-" + UUID.randomUUID());
        po.put("po", String.valueOf(pos.stream().mapToLong(p -> toLong(p.get("po"))).max().orElse(0) + 1));
        po.put("targetDate", targetDateText(order));
        po.put("confirmedDate", "");
        po.put("actualTa", "");
        po.put("orderQty", total);
        po.put("orderExtension", 0);
        po.put("lines", lines);
        po.put("firstOrderQty", total);
        po.put("orderNumber", order.getNumber());
        po.put("customerNumber", customerNumber(pos, (String) customer.get("email"), (String) customer.get("name")));
        po.put("customerName", customer.get("name"));
        po.put("recipientAddress", customer.get("recipientAddress"));
        po.put("warehouseLocation", customer.get("warehouseLocation"));
        po.put("contactNumber", customer.get("contactNumber"));
        po.put("email", customer.get("email"));
        pos.add(po);
        return pos;
    }

    /** A customer who ordered this style before keeps their number; a new one gets the next. */
    private static String customerNumber(List<Map<String, Object>> pos, String email, String name) {
        for (Map<String, Object> p : pos) {
            Object number = p.get("customerNumber");
            if (number == null || String.valueOf(number).isBlank()) continue;
            if (same(p.get("email"), email) || same(p.get("customerName"), name)) return String.valueOf(number);
        }
        return String.valueOf(pos.stream().mapToLong(p -> toLong(p.get("customerNumber"))).max().orElse(0) + 1);
    }

    private static boolean same(Object a, String b) {
        String x = a == null ? "" : String.valueOf(a).trim().toLowerCase(Locale.ROOT);
        String y = b == null ? "" : b.trim().toLowerCase(Locale.ROOT);
        return !x.isEmpty() && x.equals(y);
    }

    private static long toLong(Object v) {
        try {
            return v == null ? 0 : Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ----------------------------------------------------------------- helpers

    private static Set<String> stylesOf(TeamwearOrderDao o) {
        Set<String> out = new LinkedHashSet<>();
        o.getLines().forEach(l -> out.add(String.valueOf(l.get("articleId"))));
        return out;
    }

    private String newNumber() {
        String number;
        do {
            StringBuilder sb = new StringBuilder("TW-");
            for (int i = 0; i < 10; i++) sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            number = sb.toString();
        } while (orders.existsById(number));
        return number;
    }

    private static Map<String, Object> customerMap(Customer c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", c.name().trim());
        m.put("recipientAddress", nz(c.recipientAddress()));
        m.put("warehouseLocation", nz(c.warehouseLocation()));
        m.put("contactNumber", nz(c.contactNumber()));
        m.put("email", c.email().trim());
        return m;
    }

    private static Map<String, Object> lineMap(Line l) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("articleId", l.articleId().trim());
        m.put("colorway", l.colorway().trim());
        m.put("marketingName", nz(l.marketingName()));
        m.put("size", l.size().trim());
        m.put("qty", l.qty());
        m.put("title", nz(l.title()));
        m.put("slug", nz(l.slug()));
        m.put("image", nz(l.image()));
        m.put("price", l.price());
        return m;
    }

    private static String nz(String v) {
        return v == null ? "" : v.trim();
    }

    /** "yyyy-MM-dd" or blank (no date) from the request; an impossible date such as 2027-02-30 is a 400. */
    static LocalDate parseTargetDate(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value.trim());
        } catch (java.time.format.DateTimeParseException e) {
            throw new BadRequestException("invalidTargetDate", value);
        }
    }

    /** API keeps the pre-V42 contract: ISO date text, "" when there is none. */
    private static String targetDateText(TeamwearOrderDao o) {
        return o.getTargetDate() == null ? "" : o.getTargetDate().toString();
    }

    private static Map<String, Object> toResponse(TeamwearOrderDao o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("number", o.getNumber());
        m.put("createdAt", o.getCreatedAt());
        m.put("status", o.getStatus());
        m.put("targetDate", targetDateText(o));
        m.put("customer", o.getCustomer());
        m.put("lines", o.getLines());
        return m;
    }
}
