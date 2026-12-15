package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.UserPlatformRoleDao;
import com.familiemunshi.service.enums.RoleScope;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface UserPlatformRoleRepository  extends JpaRepository<UserPlatformRoleDao, UUID> {
    boolean existsByUser_IdAndRole_Id(UUID userId, UUID roleId);

    List<UserPlatformRoleDao> findByUser_Id(UUID userId);

    Optional<UserPlatformRoleDao> findByUser_IdAndRole_Id(
            UUID userId,
            UUID roleId
    );

    @Query("""
            SELECT COUNT(upr) > 0
            FROM UserPlatformRoleDao upr
            JOIN upr.role role
            JOIN role.permissions permission
            WHERE upr.user.id = :userId
              AND upr.user.isActive = true
              AND role.isActive = true
              AND role.scope = :scope
              AND role.branch IS NULL
              AND permission.name = :permissionCode
            """)
    boolean hasPermission(
            @Param("userId") UUID userId,
            @Param("scope") RoleScope scope,
            @Param("permissionCode") String permissionCode
    );


    @Query("""
            SELECT COUNT(upr) > 0
            FROM UserPlatformRoleDao upr
            JOIN upr.role role
            WHERE upr.user.id = :userId
              AND upr.user.isActive = true
              AND role.isActive = true
              AND role.isSystem = true
              AND role.scope = com.familiemunshi.service.enums.RoleScope.PLATFORM
              AND role.name = 'SYS_SUPER_ADMIN'
            """)
    boolean isSuperAdmin(@Param("userId") UUID userId);

    @Query("""
            SELECT DISTINCT upr.user.id
            FROM UserPlatformRoleDao upr
            JOIN upr.role role
            WHERE upr.user.isActive = true
              AND role.isActive = true
              AND role.isSystem = true
              AND role.scope = com.familiemunshi.service.enums.RoleScope.PLATFORM
              AND role.name = 'SYS_SUPER_ADMIN'
            """)
    List<UUID> findSuperAdminIds();

    // Same rule as the platform part of NotificationRepository.VISIBLE_TO_USER
    @Query("""
            SELECT DISTINCT upr.user.id
            FROM UserPlatformRoleDao upr
            JOIN upr.role role
            JOIN role.permissions permission
            WHERE upr.user.isActive = true
              AND role.isActive = true
              AND role.scope = com.familiemunshi.service.enums.RoleScope.PLATFORM
              AND role.branch IS NULL
              AND permission.name = :permissionCode
            """)
    List<UUID> findUserIdsWithPermission(@Param("permissionCode") String permissionCode);

    @Query("""
                SELECT DISTINCT role.name
                FROM UserPlatformRoleDao upr
                JOIN upr.role role
                WHERE upr.user.id = :userId
                  AND upr.user.isActive = true
                  AND role.isActive = true
                  AND role.scope = :scope
                  AND role.branch IS NULL
                ORDER BY role.name
            """)
    List<String> findEffectiveRoleNames(@Param("userId") UUID userId, @Param("scope") RoleScope scope);

    @Query("""
                SELECT DISTINCT permission.name
                FROM UserPlatformRoleDao upr
                JOIN upr.role role
                JOIN role.permissions permission
                WHERE upr.user.id = :userId
                  AND upr.user.isActive = true
                  AND role.isActive = true
                  AND role.scope = :scope
                  AND role.branch IS NULL
                ORDER BY permission.name
            """)
    List<String> findEffectivePermissionCodes(@Param("userId") UUID userId, @Param("scope") RoleScope scope);

    @Query("""
            SELECT DISTINCT permission.name
            FROM UserPlatformRoleDao upr
            JOIN upr.role role
            JOIN role.permissions permission
            WHERE upr.user.id = :userId
              AND upr.user.isActive = true
              AND role.isActive = true
              AND role.scope = :scope
              AND role.branch IS NULL
              AND role.allDepartments = true
              AND permission.name IN :permissionCodes
            """)
    Set<String> findAllDepartmentsPermissions(
            @Param("userId") UUID userId,
            @Param("scope") RoleScope scope,
            @Param("permissionCodes") Collection<String> permissionCodes
    );

    @Query("""
            SELECT DISTINCT department.id, permission.name
            FROM UserPlatformRoleDao upr
            JOIN upr.role role
            JOIN role.permissions permission
            JOIN role.departments department
            WHERE upr.user.id = :userId
              AND upr.user.isActive = true
              AND role.isActive = true
              AND role.scope = :scope
              AND role.branch IS NULL
              AND role.allDepartments = false
              AND permission.name IN :permissionCodes
            """)
    List<Object[]> findDepartmentPermissions(
            @Param("userId") UUID userId,
            @Param("scope") RoleScope scope,
            @Param("permissionCodes") Collection<String> permissionCodes
    );
}
