package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Bag, wishlist and trial room of a signed-in customer. The bag holds line
 * objects (prices are re-checked at checkout); the other two hold product
 * slugs.
 */
@Service
@RequiredArgsConstructor
public class CustomerListService {

    public static final Set<String> KINDS = Set.of("cart", "wishlist", "trial-room");
    private static final int MAX_ITEMS = 200;
    private static final int MAX_BYTES = 200_000;

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<Object> get(UUID user, String kind) {
        check(kind);
        return jdbc.queryForList("SELECT items::text FROM customer_lists WHERE user_id = :u AND kind = :k",
                        new MapSqlParameterSource("u", user).addValue("k", kind), String.class)
                .stream().findFirst()
                .map(json -> objectMapper.readValue(json, new TypeReference<List<Object>>() {
                }))
                .orElse(List.of());
    }

    @Transactional
    public List<Object> put(UUID user, String kind, List<Object> items) {
        check(kind);
        if (items.size() > MAX_ITEMS) throw new BadRequestException("customerListTooLong", MAX_ITEMS);
        boolean slugs = !"cart".equals(kind);
        for (Object item : items) {
            boolean ok = slugs ? item instanceof String s && !s.isBlank() && s.length() <= 300 : item instanceof Map<?, ?>;
            if (!ok) throw new BadRequestException("invalidCustomerList");
        }
        String json = objectMapper.writeValueAsString(slugs ? items.stream().distinct().toList() : items);
        if (json.length() > MAX_BYTES) throw new BadRequestException("customerListTooLong", MAX_ITEMS);
        jdbc.update("""
                INSERT INTO customer_lists (user_id, kind, items) VALUES (:u, :k, CAST(:items AS jsonb))
                ON CONFLICT (user_id, kind) DO UPDATE SET items = EXCLUDED.items, updated_at = now()
                """, new MapSqlParameterSource("u", user).addValue("k", kind).addValue("items", json));
        return get(user, kind);
    }

    private static void check(String kind) {
        if (!KINDS.contains(kind)) throw new BadRequestException("invalidCustomerList");
    }
}
