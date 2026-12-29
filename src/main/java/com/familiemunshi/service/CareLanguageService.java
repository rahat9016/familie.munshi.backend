package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.jpa.daos.CareLanguageDao;
import com.familiemunshi.jpa.repositories.CareLanguageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Languages added with "+" in the Care Info form (the built-in chips live in the admin panel). */
@Service
@Transactional
@RequiredArgsConstructor
public class CareLanguageService {

    private final CareLanguageRepository repository;

    @Transactional(readOnly = true)
    public List<String> list() {
        return repository.findAllByOrderByCreatedAtAsc().stream().map(CareLanguageDao::getName).toList();
    }

    /** Idempotent: an existing name (any case) is kept as is. */
    public List<String> add(String name) {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty()) throw new BadRequestException("careLanguageRequired");
        if (!repository.existsByNameIgnoreCase(clean)) repository.saveAndFlush(CareLanguageDao.builder().name(clean).build());
        return list();
    }
}
