package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/** One colorway used by one style (Style → Colorways). */
@Entity
@Table(name = "style_colorways")
@IdClass(StyleColorwayDao.Key.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StyleColorwayDao {

    @Id
    @Column(name = "style_id", nullable = false)
    private UUID styleId;

    @Id
    @Column(name = "colorway_id", nullable = false)
    private UUID colorwayId;

    @Column(nullable = false)
    private int position;

    @Column(name = "created_at", nullable = false, updatable = false, insertable = false)
    private Instant createdAt;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Key implements Serializable {
        private UUID styleId;
        private UUID colorwayId;
    }
}
