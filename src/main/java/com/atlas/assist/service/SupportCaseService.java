package com.atlas.assist.service;

import com.atlas.assist.dto.request.CreateSupportCaseRequest;
import com.atlas.assist.dto.response.PageResponse;
import com.atlas.assist.dto.response.SupportCaseResponse;
import com.atlas.assist.entity.CustomerAccount;
import com.atlas.assist.entity.PaymentInvestigation;
import com.atlas.assist.entity.SupportCase;
import com.atlas.assist.exception.BusinessRuleException;
import com.atlas.assist.exception.ConflictException;
import com.atlas.assist.exception.NotFoundException;
import com.atlas.assist.model.CaseCreation;
import com.atlas.assist.repository.CustomerAccountRepository;
import com.atlas.assist.repository.PaymentInvestigationRepository;
import com.atlas.assist.repository.SupportCaseRepository;
import com.atlas.assist.security.TenantContext;
import com.atlas.assist.util.RequestHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

@Service
public class SupportCaseService {

    private static final Logger log = LoggerFactory.getLogger(SupportCaseService.class);

    private final SupportCaseRepository caseRepository;
    private final PaymentInvestigationRepository investigationRepository;
    private final CustomerAccountRepository accountRepository;
    private final CaseNotifier notifier;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public SupportCaseService(SupportCaseRepository caseRepository,
                              PaymentInvestigationRepository investigationRepository,
                              CustomerAccountRepository accountRepository, CaseNotifier notifier,
                              PlatformTransactionManager transactionManager, Clock clock) {
        this.caseRepository = caseRepository;
        this.investigationRepository = investigationRepository;
        this.accountRepository = accountRepository;
        this.notifier = notifier;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /**
     * Creates a case, idempotently.
     * <ol>
     *   <li>Same key, same payload: returns the original case (a safe retry).</li>
     *   <li>Same key, different payload: 409 Conflict.</li>
     *   <li>Two identical requests at the same moment: the database's unique constraint lets
     *       exactly one insert win; the other re-reads and returns the winner's case.</li>
     * </ol>
     * The notification is sent only after the case is committed, and its failure never fails the request.
     */
    public CaseCreation create(String idempotencyKey, CreateSupportCaseRequest request) {
        String tenant = TenantContext.requireTenant();
        String requestHash = RequestHasher.hash(request);

        var previous = caseRepository.findByTenantIdAndIdempotencyKey(tenant, idempotencyKey);
        if (previous.isPresent()) {
            return replay(previous.get(), requestHash);
        }

        CaseCreation result;
        try {
            result = transaction.execute(status -> insert(tenant, idempotencyKey, requestHash, request));
        } catch (DataIntegrityViolationException raceLost) {
            // A concurrent request committed first, with this key or for this investigation.
            return caseRepository.findByTenantIdAndIdempotencyKey(tenant, idempotencyKey)
                    .map(winner -> replay(winner, requestHash))
                    .orElseThrow(() -> new ConflictException("A support case already exists for this investigation"));
        }
        if (!result.created()) {
            return result;
        }

        SupportCase saved = result.supportCase();
        log.info("Opened {} case {} for investigation {}", saved.getCaseType(), saved.getId(), saved.getInvestigationId());
        notifier.notifyCaseOpened(saved);
        SupportCase current = caseRepository.findById(saved.getId()).orElse(saved);
        return new CaseCreation(current, true);
    }

    @Transactional(readOnly = true)
    public SupportCase get(UUID id) {
        return caseRepository.findByIdAndTenantId(id, TenantContext.requireTenant())
                .orElseThrow(() -> new NotFoundException("Support case not found"));
    }

    @Transactional(readOnly = true)
    public PageResponse<SupportCaseResponse> list(int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
        return PageResponse.from(caseRepository.findByTenantId(TenantContext.requireTenant(), pageable),
                SupportCaseResponse::from);
    }

    private CaseCreation insert(String tenant, String idempotencyKey, String requestHash,
                                CreateSupportCaseRequest request) {
        PaymentInvestigation investigation = investigationRepository
                .findByIdAndTenantId(request.investigationId(), tenant)
                .orElseThrow(() -> new NotFoundException("Investigation not found"));

        if (!investigation.isCaseEligible()) {
            throw new BusinessRuleException("A support case is not allowed for outcome " + investigation.getOutcome());
        }

        var existing = caseRepository.findByTenantIdAndInvestigationId(tenant, investigation.getId());
        if (existing.isPresent()) {
            // Same key: a retry that raced with the original request, so replay it. Different key: a duplicate.
            if (existing.get().getIdempotencyKey().equals(idempotencyKey)) {
                return replay(existing.get(), requestHash);
            }
            throw new ConflictException("Support case " + existing.get().getId() + " already exists for this investigation");
        }

        CustomerAccount account = accountRepository.findById(investigation.getAccountId()).orElseThrow();
        SupportCase supportCase = SupportCase.open(investigation, account, request.notes().strip(),
                idempotencyKey, requestHash, OffsetDateTime.now(clock));
        // flush now so a unique-constraint violation surfaces here, inside this transaction
        return new CaseCreation(caseRepository.saveAndFlush(supportCase), true);
    }

    private static CaseCreation replay(SupportCase existing, String requestHash) {
        if (!existing.getRequestHash().equals(requestHash)) {
            throw new ConflictException("Idempotency-Key was already used with a different request");
        }
        return new CaseCreation(existing, false);
    }
}
