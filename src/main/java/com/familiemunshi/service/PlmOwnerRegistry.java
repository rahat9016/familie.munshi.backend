package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Which module owns an owner type, for the generic comment and attachment APIs. */
@Component
public class PlmOwnerRegistry {

    private final Map<CellCommentOwnerType, CellCommentOwnerResolver> resolvers = new EnumMap<>(CellCommentOwnerType.class);

    public PlmOwnerRegistry(List<CellCommentOwnerResolver> resolverBeans) {
        resolverBeans.forEach(r -> r.ownerTypes().forEach(t -> resolvers.put(t, r)));
    }

    public void requireOwner(CellCommentOwnerType type, UUID ownerId) {
        CellCommentOwnerResolver resolver = resolvers.get(type);
        if (resolver == null || ownerId == null || !resolver.exists(type, ownerId)) {
            throw new ResourceNotFoundException("cellCommentOwnerNotFound", type, ownerId);
        }
    }
}
