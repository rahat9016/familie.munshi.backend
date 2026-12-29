package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.SupplierBankAccountDao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SupplierBankAccountRepository extends JpaRepository<SupplierBankAccountDao, UUID> {
}
