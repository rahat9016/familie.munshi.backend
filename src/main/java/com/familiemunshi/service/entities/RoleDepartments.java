package com.familiemunshi.service.entities;

import java.util.List;
import java.util.UUID;

public record RoleDepartments(
        UUID roleId,
        boolean allDepartments,
        List<Department> departments
) {}
