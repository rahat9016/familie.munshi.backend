package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

/**
 * Names of active team members for PLM pickers (requester, issue owner,
 * inspected by). Only id + display name, so it needs no user-admin rights.
 */
@Tag(name = "People", description = "Active team members for pickers")
@RestController
@RequestMapping(API_BASE + PEOPLE)
@RequiredArgsConstructor
public class PeopleController {

    public record Person(UUID id, String name) {
    }

    private final JdbcTemplate jdbc;

    @PreAuthorize("@permissionAuthorizationService.hasAnyPermission(authentication, 'STYLE_VIEW', 'USER_READ')")
    @GetMapping
    @Operation(summary = "Active users as {id, name}, sorted by name.")
    public ResponseEntity<SuccessResponse<List<Person>>> list() {
        List<Person> people = jdbc.query("""
                SELECT id, trim(first_name || ' ' || last_name) AS name FROM users
                WHERE is_active ORDER BY lower(first_name), lower(last_name) LIMIT 5000
                """, (rs, i) -> new Person(rs.getObject("id", UUID.class), rs.getString("name")));
        return ResponseEntity.ok(SuccessResponse.of("People", people));
    }
}
