package com.familiemunshi.service.filters;

import com.familiemunshi.service.enums.ChatStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FindAllChatsFilter {
    @Schema(description = "Search by visitor name or email", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private String search;

    @Schema(description = "Only chats with this status", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private ChatStatus status;
}
