package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.UserPlatformRoleRepository;
import com.familiemunshi.service.entities.DepartmentAccess;
import com.familiemunshi.service.enums.PermissionCode;
import com.familiemunshi.service.enums.RoleScope;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.familiemunshi.service.enums.PermissionCode.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DepartmentAccessService {

    /** Permissions limited by role departments. Add STYLE_* here later. */
    public static final Set<String> DEPARTMENT_SCOPED_PERMISSIONS = Stream.of(
                    DEPARTMENT_CREATE, DEPARTMENT_VIEW, DEPARTMENT_LIST_VIEW, DEPARTMENT_UPDATE, DEPARTMENT_DELETE,
                    CATEGORY_CREATE, CATEGORY_VIEW, CATEGORY_LIST_VIEW, CATEGORY_UPDATE, CATEGORY_DELETE)
            .map(Enum::name)
            .collect(Collectors.toUnmodifiableSet());

    private final UserPlatformRoleRepository userPlatformRoleRepository;

    public DepartmentAccess load(Authentication authentication) {
        return load(UUID.fromString(authentication.getName()));
    }

    public DepartmentAccess load(UUID userId) {
        Set<String> everywhere = userPlatformRoleRepository.findAllDepartmentsPermissions(
                userId, RoleScope.PLATFORM, DEPARTMENT_SCOPED_PERMISSIONS);

        Map<UUID, Set<String>> perDepartment = new HashMap<>();
        for (Object[] row : userPlatformRoleRepository.findDepartmentPermissions(
                userId, RoleScope.PLATFORM, DEPARTMENT_SCOPED_PERMISSIONS)) {
            perDepartment.computeIfAbsent((UUID) row[0], k -> new HashSet<>()).add((String) row[1]);
        }

        Map<UUID, Set<String>> frozen = perDepartment.entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> Set.copyOf(e.getValue())));
        return new DepartmentAccess(Set.copyOf(everywhere), frozen);
    }

    /** Not covered -> notFound (hidden). Covered without permission -> 403. */
    public void require(DepartmentAccess access, UUID departmentId, PermissionCode permission,
                        Supplier<? extends RuntimeException> notFound) {
        if (!access.covers(departmentId)) {
            throw notFound.get();
        }
        if (!access.has(departmentId, permission)) {
            throw new AccessDeniedException("Missing " + permission.name() + " in this department");
        }
    }

    public void requireEverywhere(DepartmentAccess access, PermissionCode permission) {
        if (!access.hasEverywhere(permission)) {
            throw new AccessDeniedException(permission.name() + " is required on all departments");
        }
    }
}
