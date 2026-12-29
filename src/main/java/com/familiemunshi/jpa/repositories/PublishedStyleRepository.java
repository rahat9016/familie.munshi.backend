package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.PublishedStyleDao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PublishedStyleRepository extends JpaRepository<PublishedStyleDao, String> {

    List<PublishedStyleDao> findAllByOrderByPublishedAtDesc();
}
