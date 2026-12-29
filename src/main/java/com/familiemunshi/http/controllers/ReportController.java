package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.service.ReportService;
import com.familiemunshi.service.TownHallBoardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Reports", description = "Dashboard and Town Hall figures")
@RestController
@RequestMapping(API_BASE + REPORTS)
@RequiredArgsConstructor
@PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'REPORT_VIEW')")
public class ReportController {

    private final ReportService reports;
    private final TownHallBoardService boards;

    @GetMapping("/dashboard/stats")
    @Operation(summary = "Sales, orders and customers this month (change vs last month) and open order value.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> stats() {
        return ResponseEntity.ok(SuccessResponse.of("Dashboard stats", reports.dashboardStats()));
    }

    @GetMapping("/dashboard/revenue")
    @Operation(summary = "Monthly revenue and order count for the last months (default 12).")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> revenue(@RequestParam(defaultValue = "12") int months) {
        return ResponseEntity.ok(SuccessResponse.of("Revenue", reports.revenue(months)));
    }

    @GetMapping("/dashboard/best-selling")
    @Operation(summary = "Best-selling articles by pieces sold.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> bestSelling(@RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(SuccessResponse.of("Best selling", reports.bestSelling(limit)));
    }

    @GetMapping("/dashboard/recent-orders")
    @Operation(summary = "Latest orders.")
    public ResponseEntity<SuccessResponse<List<Map<String, Object>>>> recentOrders(@RequestParam(defaultValue = "6") int limit) {
        return ResponseEntity.ok(SuccessResponse.of("Recent orders", reports.recentOrders(limit)));
    }

    @GetMapping("/town-hall")
    @Operation(summary = "Town Hall: year summary, quarters, weekly board and notice board.")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> townHall(@RequestParam(required = false) Integer year,
                                                                         @RequestParam(defaultValue = "4") int weeks) {
        return ResponseEntity.ok(SuccessResponse.of("Town Hall", reports.townHall(year, weeks)));
    }

    @GetMapping("/town-hall/boards")
    @Operation(summary = "Town Hall article, product and order-pipeline boards for one launched style (default: newest).")
    public ResponseEntity<SuccessResponse<Map<String, Object>>> boards(@RequestParam(required = false) String style) {
        return ResponseEntity.ok(SuccessResponse.of("Town Hall boards", boards.boards(style)));
    }
}
