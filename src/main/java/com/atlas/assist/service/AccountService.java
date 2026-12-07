package com.atlas.assist.service;

import com.atlas.assist.entity.CustomerAccount;
import com.atlas.assist.exception.NotFoundException;
import com.atlas.assist.repository.CustomerAccountRepository;
import com.atlas.assist.security.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final CustomerAccountRepository repository;

    public AccountService(CustomerAccountRepository repository) {
        this.repository = repository;
    }

    /** Returns the account only if it belongs to the caller's tenant; otherwise 404. */
    @Transactional(readOnly = true)
    public CustomerAccount getAccount(String accountNumber) {
        return repository.findByTenantIdAndAccountNumber(TenantContext.requireTenant(), accountNumber)
                .orElseThrow(() -> new NotFoundException("Account not found"));
    }
}
