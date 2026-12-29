package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(name = "UpsertCellCommentRequest",
        description = "Rich-text comment on one grid cell. Empty text and no color removes the comment.")
public class UpsertCellCommentRequest {

    @Schema(description = "Comment html (sanitized on the server)", example = "<p>Check <b>MOQ</b></p>")
    @Size(max = 40000, message = "Comment is too long")
    private String html;

    @Schema(description = "Highlight color #RRGGBB, or empty for none", example = "#DBEAFE")
    @Size(max = 7, message = "Color must be #RRGGBB")
    private String color;
}
