package com.familiemunshi.service;

import com.familiemunshi.jpa.daos.DepartmentDao;
import com.familiemunshi.jpa.daos.RoleDao;
import com.familiemunshi.jpa.repositories.DepartmentRepository;
import com.familiemunshi.jpa.repositories.RoleRepository;
import com.familiemunshi.mapper.DepartmentMapper;
import com.familiemunshi.service.entities.Department;
import com.familiemunshi.service.entities.RoleDepartments;
import com.familiemunshi.service.enums.RoleScope;
import com.familiemunshi.service.exceptions.DepartmentNotFoundException;
import com.familiemunshi.service.exceptions.InvalidRolePermissionAssignmentException;
import com.familiemunshi.service.exceptions.RoleNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class RoleDepartmentService {

    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final PermissionAuthorizationService permissionAuthorizationService;

    public RoleDepartments assignRoleDepartments(UUID actorId, UUID roleId,
                                                 boolean allDepartments, Collection<UUID> departmentIds) {
        permissionAuthorizationService.requirePlatformPermission(actorId, "ROLE_PERMISSION_MANAGE");

        RoleDao role = roleRepository.findPlatformRoleByIdForUpdate(roleId, RoleScope.PLATFORM)
                .orElseThrow(() -> new RoleNotFoundException(roleId));

        if (Boolean.TRUE.equals(role.getIsSystem())) {
            throw new InvalidRolePermissionAssignmentException(
                    "Cannot change departments of a built-in system role");
        }

        Set<DepartmentDao> departments = new HashSet<>();
        if (!allDepartments) {
            Set<UUID> ids = departmentIds == null ? Set.of() : new HashSet<>(departmentIds);
            List<DepartmentDao> found = departmentRepository.findAllById(ids);
            if (found.size() != ids.size()) {
                Set<UUID> foundIds = found.stream().map(DepartmentDao::getId).collect(Collectors.toSet());
                UUID missing = ids.stream().filter(id -> !foundIds.contains(id)).findFirst().orElseThrow();
                throw new DepartmentNotFoundException(missing);
            }
            departments.addAll(found);
        }

        role.setAllDepartments(allDepartments);
        role.getDepartments().clear();
        role.getDepartments().addAll(departments);

        return toEntity(roleRepository.saveAndFlush(role));
    }

    @Transactional(readOnly = true)
    public RoleDepartments getRoleDepartments(UUID roleId) {
        RoleDao role = roleRepository.findById(roleId)
                .filter(r -> r.getScope() == RoleScope.PLATFORM && r.getBranch() == null)
                .orElseThrow(() -> new RoleNotFoundException(roleId));
        return toEntity(role);
    }

    private static RoleDepartments toEntity(RoleDao role) {
        List<Department> departments = role.getDepartments().stream()
                .map(DepartmentMapper::toEntity)
                .sorted(Comparator.comparing(Department::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new RoleDepartments(role.getId(), Boolean.TRUE.equals(role.getAllDepartments()), departments);
    }
}
