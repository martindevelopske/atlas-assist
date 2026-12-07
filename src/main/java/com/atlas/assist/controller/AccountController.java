package com.atlas.assist.controller;

import com.atlas.assist.dto.response.AccountResponse;
import com.atlas.assist.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/{accountNumber}")
    @Operation(summary = "Find a customer account in the caller's tenant")
    public AccountResponse getAccount(
            @PathVariable @Pattern(regexp = "[A-Z0-9-]{3,30}", message = "invalid account number") String accountNumber) {
        return AccountResponse.from(accountService.getAccount(accountNumber));
    }
}
