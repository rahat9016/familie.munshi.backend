package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.AssignRoleDepartmentsRequest;
import com.familiemunshi.http.dtos.requests.AssignRolePermissionsRequest;
import com.familiemunshi.http.dtos.requests.CreateRoleRequest;
import com.familiemunshi.http.dtos.responses.*;
import com.familiemunshi.service.PermissionService;
import com.familiemunshi.service.RoleDepartmentService;
import com.familiemunshi.service.RoleService;
import com.familiemunshi.service.entities.RoleDepartments;
import com.familiemunshi.service.entities.Role;
import com.familiemunshi.service.entities.RolePermissions;
import com.familiemunshi.service.filters.FindAllRolesFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Roles", description = "APIs for managing roles")
@RestController
@RequestMapping(API_BASE + SYSTEM + ROLES)
@AllArgsConstructor
public class SystemRoleController {
    private final RoleService roleService;
    private final PermissionService permissionService;
    private final RoleDepartmentService roleDepartmentService;

    @PostMapping(consumes = "application/json")
    public ResponseEntity<SuccessResponse<RoleResponse>> createRole(@Valid @RequestBody CreateRoleRequest request) {
        Role role = request.toEntity();
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(SuccessResponse
                        .of("Role created successfully", new RoleResponse(roleService.createSystemRole(role))));
    }

    @GetMapping(ID)
    public ResponseEntity<SuccessResponse<RoleResponse>> getRoleById(@PathVariable("id") String roleId) {
        Role role = roleService.getRoleById(java.util.UUID.fromString(roleId));
        return ResponseEntity.ok(SuccessResponse.of("Role retrieved successfully", new RoleResponse(role)));
    }


    @GetMapping
    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ROLE_READ')")
    @Operation(
            summary = "Get all system roles", description = "Search and filter platform roles with pagination.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Roles retrieved successfully"),
                    @ApiResponse(responseCode = "400", description = "Invalid pagination or filter values"),
                    @ApiResponse(responseCode = "401", description = "Authentication required"),
                    @ApiResponse(responseCode = "403", description = "ROLE_READ permission required")
            }
    )
    public ResponseEntity<PaginatedResponse<RoleResponse>> getAllRoles(
            @Valid @ParameterObject FindAllRolesFilter filter,
            @Parameter(description = "Page number starting from 1", example = "1")
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "Number of records per page, maximum 100", example = "20")
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        Pageable pageable = PageRequest
                .of(page - 1, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<Role> roles = roleService.getAllRolesByFilter(filter, pageable);

        List<RoleResponse> response = roles
                .getContent()
                .stream()
                .map(RoleResponse::new)
                .toList();

        return ResponseEntity.ok(PaginatedResponse.of("Roles retrieved successfully", roles, response));
    }


    @PostMapping(
            value = ID + PERMISSIONS,
            consumes = "application/json"
    )
    @PreAuthorize(
            "@permissionAuthorizationService.hasPermission(authentication, 'ROLE_PERMISSION_MANAGE')"
    )
    @Operation(
            summary = "Assign permissions to a platform role",
            description = "Adds permissions and returns the complete assigned permission tree.",
            responses = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "Permissions assigned successfully"
                    ),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Invalid permission assignment"
                    ),
                    @ApiResponse(
                            responseCode = "401",
                            description = "Authentication required"
                    ),
                    @ApiResponse(
                            responseCode = "403",
                            description = "Permission denied"
                    ),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Role or permission not found"
                    )
            }
    )
    public ResponseEntity<SuccessResponse<RolePermissionsResponse>>
    assignRolePermissions(
            Authentication authentication,
            @PathVariable("id") UUID roleId,
            @Valid @RequestBody AssignRolePermissionsRequest request
    ) {
        UUID userId = UUID.fromString(authentication.getName());

        RolePermissions savedPermissions =
                roleService.assignPlatformRolePermissions(
                        userId,
                        request.toEntity(roleId)
                );

        List<ModulePermissionTreeResponse> permissionTree =
                permissionService.toModulePermissionTree(
                        savedPermissions.permissionCodes()
                                .stream()
                                .toList()
                );

        RolePermissionsResponse response =
                new RolePermissionsResponse(
                        savedPermissions.roleId(),
                        permissionTree
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(
                SuccessResponse.of(
                        "Platform role permissions assigned successfully",
                        response
                )
        );
    }

    @PutMapping(value = ID + DEPARTMENTS, consumes = "application/json")
    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ROLE_PERMISSION_MANAGE')")
    @Operation(
            summary = "Set which departments a platform role covers",
            description = "allDepartments=true: every department, including future ones. "
                    + "allDepartments=false: only departmentIds. Replaces the previous set.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Role departments saved"),
                    @ApiResponse(responseCode = "400", description = "Invalid body or built-in system role"),
                    @ApiResponse(responseCode = "401", description = "Authentication required"),
                    @ApiResponse(responseCode = "403", description = "ROLE_PERMISSION_MANAGE permission required"),
                    @ApiResponse(responseCode = "404", description = "Role or department not found")
            }
    )
    public ResponseEntity<SuccessResponse<RoleDepartmentsResponse>> assignRoleDepartments(
            Authentication authentication,
            @PathVariable("id") UUID roleId,
            @Valid @RequestBody AssignRoleDepartmentsRequest request) {

        UUID userId = UUID.fromString(authentication.getName());
        RoleDepartments saved = roleDepartmentService.assignRoleDepartments(
                userId, roleId, request.getAllDepartments(), request.getDepartmentIds());
        return ResponseEntity.ok(SuccessResponse.of(
                "Role departments saved successfully", RoleDepartmentsResponse.from(saved)));
    }

    @GetMapping(ID + PERMISSIONS)
    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ROLE_READ')")
    @Operation(
            summary = "Get permissions assigned to a platform role",
            description = "Returns all permissions assigned to the role, grouped by module.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Role permissions retrieved successfully"),
                    @ApiResponse(responseCode = "401", description = "Authentication required"),
                    @ApiResponse(responseCode = "403", description = "ROLE_READ permission required"),
                    @ApiResponse(responseCode = "404", description = "Role not found")
            }
    )
    public ResponseEntity<SuccessResponse<RolePermissionsResponse>> getRolePermissions(
            @PathVariable("id") UUID roleId
    ) {
        RolePermissions rolePermissions = roleService.getRolePermissions(roleId);

        List<ModulePermissionTreeResponse> permissionTree =
                permissionService.toModulePermissionTree(
                        rolePermissions.permissionCodes().stream().toList()
                );

        return ResponseEntity.ok(SuccessResponse.of(
                "Role permissions retrieved successfully",
                new RolePermissionsResponse(rolePermissions.roleId(), permissionTree)
        ));
    }

    @GetMapping(ID + DEPARTMENTS)
    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'ROLE_READ')")
    @Operation(summary = "Get departments a platform role covers", responses = {
            @ApiResponse(responseCode = "200", description = "Role departments retrieved"),
            @ApiResponse(responseCode = "403", description = "ROLE_READ permission required"),
            @ApiResponse(responseCode = "404", description = "Role not found")
    })
    public ResponseEntity<SuccessResponse<RoleDepartmentsResponse>> getRoleDepartments(
            @PathVariable("id") UUID roleId) {

        return ResponseEntity.ok(SuccessResponse.of("Role departments retrieved successfully",
                RoleDepartmentsResponse.from(roleDepartmentService.getRoleDepartments(roleId))));
    }
}
