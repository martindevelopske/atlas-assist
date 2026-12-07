package com.atlas.assist.repository;

import com.atlas.assist.entity.CustomerAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerAccountRepository extends JpaRepository<CustomerAccount, Long> {

    /** The only lookup the service uses: always scoped to a tenant. */
    Optional<CustomerAccount> findByTenantIdAndAccountNumber(String tenantId, String accountNumber);
}
