package com.familiemunshi.service;

import com.familiemunshi.service.enums.CellCommentOwnerType;

import java.util.Set;
import java.util.UUID;

/**
 * Implemented once per module: tells the generic cell-comment API which
 * owner types the module owns and whether a given owner row exists.
 */
public interface CellCommentOwnerResolver {

    Set<CellCommentOwnerType> ownerTypes();

    boolean exists(CellCommentOwnerType type, UUID ownerId);
}
