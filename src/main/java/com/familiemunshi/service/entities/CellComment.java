package com.familiemunshi.service.entities;

import lombok.Builder;

/** One grid cell comment: sanitized rich-text html plus an optional highlight color ("" = none). */
@Builder
public record CellComment(String html, String color) {
}
