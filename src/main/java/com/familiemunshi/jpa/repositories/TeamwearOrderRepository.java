package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.TeamwearOrderDao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TeamwearOrderRepository extends JpaRepository<TeamwearOrderDao, String> {

    List<TeamwearOrderDao> findAllByOrderByCreatedAtDesc();

    List<TeamwearOrderDao> findAllByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
