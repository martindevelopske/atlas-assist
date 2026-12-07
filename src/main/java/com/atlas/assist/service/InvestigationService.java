package com.atlas.assist.service;

import com.atlas.assist.client.PaymentProviderClient;
import com.atlas.assist.dto.request.InvestigateRequest;
import com.atlas.assist.dto.response.InvestigationResponse;
import com.atlas.assist.entity.CustomerAccount;
import com.atlas.assist.entity.PaymentInvestigation;
import com.atlas.assist.model.InvestigationDecision;
import com.atlas.assist.model.PaymentLookup;
import com.atlas.assist.repository.PaymentInvestigationRepository;
import com.atlas.assist.security.TenantContext;
import com.atlas.assist.util.Masking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

@Service
public class InvestigationService {

    private static final Logger log = LoggerFactory.getLogger(InvestigationService.class);

    private final AccountService accountService;
    private final PaymentProviderClient provider;
    private final InvestigationPolicy policy;
    private final PaymentInvestigationRepository repository;
    private final Clock clock;

    public InvestigationService(AccountService accountService, PaymentProviderClient provider,
                                InvestigationPolicy policy, PaymentInvestigationRepository repository, Clock clock) {
        this.accountService = accountService;
        this.provider = provider;
        this.policy = policy;
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public InvestigationResponse investigate(InvestigateRequest request) {
        String tenant = TenantContext.requireTenant();
        // 404 if the account isn't in the caller's tenant, before the provider is ever called.
        CustomerAccount account = accountService.getAccount(request.accountNumber());

        PaymentLookup lookup = lookUp(tenant, account.getAccountNumber(), request.paymentReference());
        InvestigationDecision decision = policy.decide(lookup);

        PaymentInvestigation investigation = repository.save(new PaymentInvestigation(
                tenant, account.getId(), request.paymentReference(), decision, OffsetDateTime.now(clock)));

        log.info("Investigation {} for account {} reference {}: {}", investigation.getId(),
                Masking.maskTail(account.getAccountNumber()), request.paymentReference(), decision.outcome());
        return InvestigationResponse.of(investigation, account.getAccountNumber(), decision);
    }

    private PaymentLookup lookUp(String tenant, String accountNumber, String paymentReference) {
        try {
            return provider.findPayment(tenant, accountNumber, paymentReference)
                    .<PaymentLookup>map(PaymentLookup.Found::new)
                    .orElseGet(PaymentLookup.NotFound::new);
        } catch (RuntimeException e) {
            // Any provider failure means the payment state is unknown: never treat it as "not found".
            log.warn("Payment provider failed for reference {}: {}", paymentReference, e.getMessage());
            return new PaymentLookup.Unavailable();
        }
    }
}
