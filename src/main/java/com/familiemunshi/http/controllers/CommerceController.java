package com.familiemunshi.http.controllers;

import com.familiemunshi.common.utils.FileDownloads;
import com.familiemunshi.http.dtos.requests.CommerceRequests.*;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.jpa.daos.PlmFileDao;
import com.familiemunshi.service.PlmFileService;
import com.familiemunshi.service.PublishedStyleService;
import com.familiemunshi.service.TeamwearOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Commerce", description = "Published styles for the website and Custom-Teamwear orders")
@RestController
@RequestMapping(API_BASE)
@RequiredArgsConstructor
public class CommerceController {

    private final PublishedStyleService publishedStyles;
    private final TeamwearOrderService teamwearOrders;
    private final PlmFileService plmFiles;
    private final com.familiemunshi.service.TownHallBoardService townHallBoards;

    // ------------------------------------------------------------ published styles

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_UPDATE')")
    @PutMapping(value = PUBLISHED_STYLES + "/{number}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Publish or update a style on the website.")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> publish(@PathVariable String number,
                                                                        @Valid @RequestBody PublishedStyleRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Style published successfully",
                publishedStyles.publish(number, request.data())));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_UPDATE')")
    @DeleteMapping(PUBLISHED_STYLES + "/{number}")
    @Operation(summary = "Take a style off the website.")
    public ResponseEntity<SuccessResponse<Void>> unpublish(@PathVariable String number) {
        publishedStyles.unpublish(number);
        return ResponseEntity.ok(SuccessResponse.of("Style unpublished successfully", null));
    }

    @GetMapping(PUBLIC_SHOP + PUBLISHED_STYLES)
    @Operation(summary = "Public: published styles, newest first.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> listPublished() {
        return ResponseEntity.ok(SuccessResponse.of("Published styles retrieved successfully", publishedStyles.list()));
    }

    @PostMapping(PUBLIC_SHOP + PUBLISHED_STYLES + "/{number}/views")
    @Operation(summary = "Public: count one product page view (Town Hall viewers).")
    public ResponseEntity<Void> view(@PathVariable String number) {
        townHallBoards.countView(number);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(PUBLIC_SHOP + PUBLISHED_STYLES + "/{number}/files/{fileId}")
    @Operation(summary = "Public: a file (video) a published style refers to.")
    public ResponseEntity<InputStreamResource> publishedFile(@PathVariable String number, @PathVariable String fileId) {
        PlmFileDao file = publishedStyles.referencedFile(number, fileId);
        return FileDownloads.inline(file.getContentType(), file.getSizeBytes(), plmFiles.open(file));
    }

    // ------------------------------------------------------------ teamwear orders

    @PostMapping(value = PUBLIC_SHOP + TEAMWEAR_ORDERS, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Public: place a Custom-Teamwear order (linked to the customer when signed in).")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> place(Authentication auth,
                                                                      @Valid @RequestBody TeamwearOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.of("Order placed successfully",
                teamwearOrders.place(request, userId(auth))));
    }

    @PostMapping(value = PUBLIC_SHOP + TEAMWEAR_ORDERS + "/lookup", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Public: orders by number + the email they were placed with.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> lookup(@Valid @RequestBody LookupRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Orders retrieved successfully", teamwearOrders.lookup(request.orders())));
    }

    @PostMapping(value = PUBLIC_SHOP + TEAMWEAR_ORDERS + "/{number}/cancel", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Public: the customer cancels (email of the order required).")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> cancel(Authentication auth, @PathVariable String number,
                                                                       @Valid @RequestBody CancelRequest request) {
        return ResponseEntity.ok(SuccessResponse.of("Order cancelled successfully",
                teamwearOrders.cancel(number, request.email(), userId(auth))));
    }

    @GetMapping(TEAMWEAR_ORDERS + "/mine")
    @Operation(summary = "Orders of the signed-in customer.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> mine(Authentication auth) {
        return ResponseEntity.ok(SuccessResponse.of("Orders retrieved successfully",
                teamwearOrders.mine(UUID.fromString(auth.getName()))));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'STYLE_VIEW')")
    @GetMapping(TEAMWEAR_ORDERS)
    @Operation(summary = "Every Custom-Teamwear order, newest first.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> all() {
        return ResponseEntity.ok(SuccessResponse.of("Orders retrieved successfully", teamwearOrders.all()));
    }

    private static UUID userId(Authentication auth) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken) return null;
        try {
            return UUID.fromString(auth.getName());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
