package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "box_items")
@IdClass(BoxItemDao.Key.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoxItemDao {

    @Id
    @Column(name = "box_id", nullable = false)
    private UUID boxId;

    @Id
    @Column(name = "style_number", nullable = false, length = 20)
    private String styleNumber;

    @Id
    @Column(nullable = false, length = 60)
    private String colorway;

    @Id
    @Column(nullable = false, length = 40)
    private String size;

    @Column(nullable = false)
    private int qty;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private UUID boxId;
        private String styleNumber;
        private String colorway;
        private String size;
    }
}
