package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Discount codes for the web shop. */
@Service
@RequiredArgsConstructor
public class CouponService {

    public record Coupon(UUID id, String code, String discountType, BigDecimal discountValue, BigDecimal minOrderAmount,
                         BigDecimal maxDiscount, Integer usageLimit, int usedCount, LocalDate expiresAt,
                         boolean isActive, Instant createdAt) {
    }

    public record CouponInput(String code, String discountType, BigDecimal discountValue, BigDecimal minOrderAmount,
                              BigDecimal maxDiscount, Integer usageLimit, LocalDate expiresAt, Boolean isActive) {
    }

    public record Applied(String code, BigDecimal discount) {
    }

    private static final RowMapper<Coupon> ROW = (rs, i) -> new Coupon(
            rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("discount_type"),
            rs.getBigDecimal("discount_value"), rs.getBigDecimal("min_order_amount"), rs.getBigDecimal("max_discount"),
            (Integer) rs.getObject("usage_limit"), rs.getInt("used_count"), rs.getObject("expires_at", LocalDate.class),
            rs.getBoolean("is_active"), rs.getTimestamp("created_at").toInstant());

    private final NamedParameterJdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public List<Coupon> list() {
        return jdbc.query("SELECT * FROM coupons ORDER BY created_at DESC, id", new MapSqlParameterSource(), ROW);
    }

    @Transactional
    public Coupon create(CouponInput in) {
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("""
                    INSERT INTO coupons (id, code, discount_type, discount_value, min_order_amount, max_discount, usage_limit, expires_at, is_active)
                    VALUES (:id, :code, :type, :value, :min, :max, :limit, :expires, :active)
                    """, new MapSqlParameterSource()
                    .addValue("id", id).addValue("code", normalize(in.code())).addValue("type", in.discountType())
                    .addValue("value", in.discountValue())
                    .addValue("min", in.minOrderAmount() == null ? BigDecimal.ZERO : in.minOrderAmount())
                    .addValue("max", in.maxDiscount()).addValue("limit", in.usageLimit())
                    .addValue("expires", in.expiresAt()).addValue("active", in.isActive() == null || in.isActive()));
        } catch (DuplicateKeyException e) {
            throw new ConflictException("couponCodeTaken", new Object[]{normalize(in.code())});
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new BadRequestException("invalidCoupon");
        }
        return get(id);
    }

    @Transactional
    public Coupon update(UUID id, CouponInput in) {
        get(id);
        MapSqlParameterSource p = new MapSqlParameterSource("id", id);
        StringBuilder set = new StringBuilder("updated_at = now()");
        if (in.code() != null) set(set, p, "code", normalize(in.code()));
        if (in.discountType() != null) set(set, p, "discount_type", in.discountType());
        if (in.discountValue() != null) set(set, p, "discount_value", in.discountValue());
        if (in.minOrderAmount() != null) set(set, p, "min_order_amount", in.minOrderAmount());
        if (in.maxDiscount() != null) set(set, p, "max_discount", in.maxDiscount().signum() == 0 ? null : in.maxDiscount());
        if (in.usageLimit() != null) set(set, p, "usage_limit", in.usageLimit() == 0 ? null : in.usageLimit());
        if (in.expiresAt() != null) set(set, p, "expires_at", in.expiresAt());
        if (in.isActive() != null) set(set, p, "is_active", in.isActive());
        try {
            jdbc.update("UPDATE coupons SET " + set + " WHERE id = :id", p);
        } catch (DuplicateKeyException e) {
            throw new ConflictException("couponCodeTaken", new Object[]{in.code()});
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new BadRequestException("invalidCoupon");
        }
        return get(id);
    }

    @Transactional
    public void delete(UUID id) {
        if (jdbc.update("DELETE FROM coupons WHERE id = :id", new MapSqlParameterSource("id", id)) == 0) {
            throw new ResourceNotFoundException("couponNotFound", id);
        }
    }

    /** Discount the code gives on this subtotal (no usage is counted). */
    @Transactional(readOnly = true)
    public Applied quote(String code, BigDecimal subtotal) {
        Coupon c = find(code);
        return new Applied(c.code(), discountOf(c, subtotal));
    }

    /** Applies the code for a new order and counts one use (atomic against the limit). */
    @Transactional
    public Applied redeem(String code, BigDecimal subtotal) {
        Coupon c = find(code);
        BigDecimal discount = discountOf(c, subtotal);
        int updated = jdbc.update("""
                UPDATE coupons SET used_count = used_count + 1, updated_at = now()
                WHERE id = :id AND (usage_limit IS NULL OR used_count < usage_limit)
                """, new MapSqlParameterSource("id", c.id()));
        if (updated == 0) throw new BadRequestException("couponUsedUp");
        return new Applied(c.code(), discount);
    }

    private Coupon find(String code) {
        Coupon c = jdbc.query("SELECT * FROM coupons WHERE upper(code) = :code", new MapSqlParameterSource("code", normalize(code)), ROW)
                .stream().findFirst().orElseThrow(() -> new BadRequestException("couponInvalid"));
        if (!c.isActive() || (c.expiresAt() != null && c.expiresAt().isBefore(LocalDate.now()))) {
            throw new BadRequestException("couponInvalid");
        }
        if (c.usageLimit() != null && c.usedCount() >= c.usageLimit()) throw new BadRequestException("couponUsedUp");
        return c;
    }

    private static BigDecimal discountOf(Coupon c, BigDecimal subtotal) {
        if (subtotal.compareTo(c.minOrderAmount()) < 0) {
            throw new BadRequestException("couponMinimum", c.minOrderAmount().setScale(2, RoundingMode.HALF_UP));
        }
        BigDecimal d = "PERCENTAGE".equals(c.discountType())
                ? subtotal.multiply(c.discountValue()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : c.discountValue();
        if (c.maxDiscount() != null && d.compareTo(c.maxDiscount()) > 0) d = c.maxDiscount();
        return d.min(subtotal).setScale(2, RoundingMode.HALF_UP);
    }

    private Coupon get(UUID id) {
        return jdbc.query("SELECT * FROM coupons WHERE id = :id", new MapSqlParameterSource("id", id), ROW)
                .stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("couponNotFound", id));
    }

    private static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private static void set(StringBuilder set, MapSqlParameterSource p, String column, Object value) {
        set.append(", ").append(column).append(" = :").append(column);
        p.addValue(column, value);
    }
}
