package com.familiemunshi.service;

import com.familiemunshi.common.utils.Util;
import com.familiemunshi.http.dtos.requests.UpdateDepartmentRequest;
import com.familiemunshi.jpa.daos.DepartmentDao;
import com.familiemunshi.jpa.repositories.CategoryRepository;
import com.familiemunshi.jpa.repositories.DepartmentRepository;
import com.familiemunshi.mapper.DepartmentMapper;
import com.familiemunshi.service.entities.Department;
import com.familiemunshi.service.entities.DepartmentAccess;
import com.familiemunshi.service.exceptions.DepartmentAlreadyExistsException;
import com.familiemunshi.service.exceptions.DepartmentHasCategoriesException;
import com.familiemunshi.service.exceptions.DepartmentNotFoundException;
import com.familiemunshi.service.filters.FindAllDepartmentsFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

import static com.familiemunshi.service.enums.PermissionCode.*;

@Service
@Transactional
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final DepartmentAccessService accessService;

    // ------------------------------------------------------------------ CRUD

    public Department createDepartment(DepartmentAccess access, Department department) {
        accessService.requireEverywhere(access, DEPARTMENT_CREATE);
        if (departmentRepository.existsByNameIgnoreCase(department.name())) {
            throw new DepartmentAlreadyExistsException(department.name());
        }
        DepartmentDao saved = departmentRepository.saveAndFlush(DepartmentMapper.toDao(department));
        return DepartmentMapper.toEntity(saved);
    }

    @Transactional(readOnly = true)
    public Page<Department> getAllDepartmentsByFilter(DepartmentAccess access,
                                                      FindAllDepartmentsFilter filter,
                                                      Pageable pageable) {
        String pattern = Util.toSearchPattern(filter.getSearch());

        if (access.hasEverywhere(DEPARTMENT_LIST_VIEW)) {
            return departmentRepository.findAllByFilters(pattern, filter.getIsActive(), pageable)
                    .map(DepartmentMapper::toEntity);
        }

        Set<UUID> ids = access.departmentsWith(DEPARTMENT_LIST_VIEW);
        if (ids.isEmpty()) {
            return Page.empty(pageable);
        }
        return departmentRepository.findAllByFiltersInDepartments(pattern, filter.getIsActive(), ids, pageable)
                .map(DepartmentMapper::toEntity);
    }

    @Transactional(readOnly = true)
    public Department getDepartmentById(DepartmentAccess access, UUID id) {
        accessService.require(access, id, DEPARTMENT_VIEW, () -> new DepartmentNotFoundException(id));
        return DepartmentMapper.toEntity(findDepartmentDao(id));
    }

    public Department updateDepartment(DepartmentAccess access, UUID id, UpdateDepartmentRequest r) {
        accessService.require(access, id, DEPARTMENT_UPDATE, () -> new DepartmentNotFoundException(id));
        DepartmentDao dao = findDepartmentDao(id);

        if (r.getName() != null && !r.getName().isBlank()) {
            String name = r.getName().trim();
            if (departmentRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
                throw new DepartmentAlreadyExistsException(name);
            }
            dao.setName(name);
        }
        if (r.getIsActive() != null) dao.setActive(r.getIsActive());

        return DepartmentMapper.toEntity(departmentRepository.saveAndFlush(dao));
    }

    public void deleteDepartment(DepartmentAccess access, UUID id) {
        accessService.requireEverywhere(access, DEPARTMENT_DELETE);
        DepartmentDao dao = findDepartmentDao(id);
        if (categoryRepository.existsByDepartmentId(id)) {
            throw new DepartmentHasCategoriesException(id);
        }
        departmentRepository.delete(dao);
    }

    // --------------------------------------------------------------- Helpers

    private DepartmentDao findDepartmentDao(UUID id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new DepartmentNotFoundException(id));
    }
}
