package com.familiemunshi.service;

import com.familiemunshi.jpa.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** "First Last" of a user, stamped on rows as created-by / added-by text. */
@Service
@RequiredArgsConstructor
public class UserDisplayNameService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public String nameOf(UUID userId) {
        if (userId == null) return "System";
        return userRepository.findById(userId)
                .map(u -> Stream.of(u.getFirstName(), u.getLastName())
                        .filter(s -> s != null && !s.isBlank())
                        .collect(Collectors.joining(" ")))
                .filter(s -> !s.isBlank())
                .orElse("Unknown user");
    }
}
