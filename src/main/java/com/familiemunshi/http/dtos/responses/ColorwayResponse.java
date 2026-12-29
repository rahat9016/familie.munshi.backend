package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.CellComment;
import com.familiemunshi.service.entities.Colorway;
import lombok.Getter;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Getter
public class ColorwayResponse {

    private final UUID id;
    private final String code;
    private final String marketingName;
    private final String name;
    private final String colorSpecification;
    private final String description;
    private final String colorStandard;
    private final String colorReference;
    private final String hexCode;
    private final boolean isActive;
    private final boolean inTheme;
    private final boolean sustainabilityLabel;
    private final boolean planSms;
    private final boolean plan3dSms;
    private final boolean actualSms;
    private final int imageCount;
    private final List<ImageResponse> images;
    /** Grid cell comments, keyed by column key. */
    private final Map<String, CellComment> cellComments;
    private final Instant createdAt;
    private final Instant updatedAt;

    public record ImageResponse(UUID id, String url, Integer position) {
    }

    public ColorwayResponse(Colorway c, List<ImageResponse> images, Map<String, CellComment> cellComments) {
        this.id = c.id();
        this.code = c.code();
        this.marketingName = c.marketingName();
        this.name = c.name();
        this.colorSpecification = c.colorSpecification();
        this.description = c.description();
        this.colorStandard = c.colorStandard();
        this.colorReference = c.colorReference();
        this.hexCode = c.hexCode();
        this.isActive = c.isActive();
        this.inTheme = c.inTheme();
        this.sustainabilityLabel = c.sustainabilityLabel();
        this.planSms = c.planSms();
        this.plan3dSms = c.plan3dSms();
        this.actualSms = c.actualSms();
        this.imageCount = images.size();
        this.images = images;
        this.cellComments = cellComments == null ? Map.of() : cellComments;
        this.createdAt = c.createdAt();
        this.updatedAt = c.updatedAt();
    }
}
