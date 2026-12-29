package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The signed-in customer's address book; every query is scoped to the owner. */
@Service
@RequiredArgsConstructor
public class CustomerAddressService {

    public record Address(UUID id, String addressType, String firstName, String lastName, String phone,
                          String email, String company, String country, String city, String region, String area,
                          String addressLine1, String addressLine2, String zipCode, boolean isDefault,
                          Instant createdAt) {
    }

    /** Field name → column; the request map holds only the fields that were sent. */
    private static final Map<String, String> COLUMNS = Map.ofEntries(
            Map.entry("addressType", "address_type"), Map.entry("firstName", "first_name"),
            Map.entry("lastName", "last_name"), Map.entry("phone", "phone"), Map.entry("email", "email"),
            Map.entry("company", "company"), Map.entry("country", "country"), Map.entry("city", "city"),
            Map.entry("region", "region"), Map.entry("area", "area"), Map.entry("addressLine1", "address_line1"),
            Map.entry("addressLine2", "address_line2"), Map.entry("zipCode", "zip_code"));

    private static final RowMapper<Address> ROW = (rs, i) -> new Address(
            rs.getObject("id", UUID.class), rs.getString("address_type"), rs.getString("first_name"),
            rs.getString("last_name"), rs.getString("phone"), rs.getString("email"), rs.getString("company"),
            rs.getString("country"), rs.getString("city"), rs.getString("region"), rs.getString("area"),
            rs.getString("address_line1"), rs.getString("address_line2"), rs.getString("zip_code"),
            rs.getBoolean("is_default"), rs.getTimestamp("created_at").toInstant());

    private final NamedParameterJdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Address> list(UUID user) {
        return jdbc.query("SELECT * FROM customer_addresses WHERE user_id = :user ORDER BY is_default DESC, created_at, id",
                Map.of("user", user), ROW);
    }

    /** New address; the first one, or one sent with isDefault, becomes the default. */
    @Transactional
    public Address create(UUID user, Map<String, String> fields, Boolean isDefault) {
        UUID id = UUID.randomUUID();
        Integer count = jdbc.queryForObject("SELECT count(*) FROM customer_addresses WHERE user_id = :user",
                Map.of("user", user), Integer.class);
        boolean makeDefault = Boolean.TRUE.equals(isDefault) || count == null || count == 0;
        if (makeDefault) clearDefault(user);
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("id", id).addValue("user", user)
                .addValue("def", makeDefault);
        StringBuilder cols = new StringBuilder("id, user_id, is_default");
        StringBuilder vals = new StringBuilder(":id, :user, :def");
        fields.forEach((field, value) -> {
            cols.append(", ").append(COLUMNS.get(field));
            vals.append(", :").append(field);
            p.addValue(field, value);
        });
        jdbc.update("INSERT INTO customer_addresses (" + cols + ") VALUES (" + vals + ")", p);
        return get(user, id);
    }

    /** Partial update; isDefault=true moves the default here. */
    @Transactional
    public Address update(UUID user, UUID id, Map<String, String> fields, Boolean isDefault) {
        get(user, id);
        if (Boolean.TRUE.equals(isDefault)) clearDefault(user);
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("id", id).addValue("user", user);
        StringBuilder set = new StringBuilder("updated_at = now()");
        fields.forEach((field, value) -> {
            set.append(", ").append(COLUMNS.get(field)).append(" = :").append(field);
            p.addValue(field, value);
        });
        if (Boolean.TRUE.equals(isDefault)) set.append(", is_default = true");
        jdbc.update("UPDATE customer_addresses SET " + set + " WHERE id = :id AND user_id = :user", p);
        return get(user, id);
    }

    /** Delete; when the default goes, the oldest remaining address takes over. */
    @Transactional
    public void delete(UUID user, UUID id) {
        Address gone = get(user, id);
        jdbc.update("DELETE FROM customer_addresses WHERE id = :id AND user_id = :user", Map.of("id", id, "user", user));
        if (gone.isDefault()) {
            jdbc.update("""
                    UPDATE customer_addresses SET is_default = true, updated_at = now() WHERE id =
                      (SELECT id FROM customer_addresses WHERE user_id = :user ORDER BY created_at, id LIMIT 1)
                    """, Map.of("user", user));
        }
    }

    public Address get(UUID user, UUID id) {
        return jdbc.query("SELECT * FROM customer_addresses WHERE id = :id AND user_id = :user",
                        Map.of("id", id, "user", user), ROW)
                .stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("addressNotFound", id));
    }

    /** Only known fields (column names come from the fixed map, never from input). */
    public static Map<String, String> known(Map<String, String> raw) {
        Map<String, String> out = new LinkedHashMap<>();
        raw.forEach((k, v) -> {
            if (COLUMNS.containsKey(k)) out.put(k, v);
        });
        return out;
    }

    private void clearDefault(UUID user) {
        jdbc.update("UPDATE customer_addresses SET is_default = false, updated_at = now() WHERE user_id = :user AND is_default",
                Map.of("user", user));
    }
}
