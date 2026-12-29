package com.familiemunshi.common.utils;

import com.familiemunshi.common.exceptions.BadRequestException;

import java.util.*;
import java.util.function.Function;

/** Drag & drop ordering shared by every PLM grid. */
public final class Positions {

    private Positions() {
    }

    /**
     * Writes position 0..n-1 following `orderedIds`, which must list every
     * row exactly once (else 400 with `errorKey`).
     */
    public static <T> void apply(List<T> rows, List<UUID> orderedIds, Function<T, UUID> idOf,
                                 java.util.function.ObjIntConsumer<T> setPosition, String errorKey) {
        Map<UUID, T> byId = new HashMap<>();
        rows.forEach(r -> byId.put(idOf.apply(r), r));
        if (orderedIds == null || orderedIds.size() != byId.size() || !byId.keySet().equals(new HashSet<>(orderedIds))) {
            throw new BadRequestException(errorKey);
        }
        for (int i = 0; i < orderedIds.size(); i++) setPosition.accept(byId.get(orderedIds.get(i)), i);
    }
}
