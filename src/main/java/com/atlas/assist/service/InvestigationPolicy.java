package com.atlas.assist.service;

import com.atlas.assist.enums.CaseType;
import com.atlas.assist.enums.InvestigationOutcome;
import com.atlas.assist.model.InvestigationDecision;
import com.atlas.assist.model.PaymentLookup;
import com.atlas.assist.model.ProviderPayment;
import org.springframework.stereotype.Component;

/**
 * The investigation rules from the specification, as a pure function with no I/O.
 *
 * <pre>
 * Applied, token available  -> return the existing token; no case
 * Applied, token missing    -> allow a review case
 * Pending                   -> advise waiting; no case
 * Reversed                  -> allow a review case; no token
 * Not found                 -> allow a missing-payment case
 * Provider unavailable      -> advise retrying; never report the payment as missing
 * </pre>
 */
@Component
public class InvestigationPolicy {

    public InvestigationDecision decide(PaymentLookup lookup) {
        return switch (lookup) {
            case PaymentLookup.Found found -> decideFound(found.payment());
            case PaymentLookup.NotFound notFound -> new InvestigationDecision(
                    InvestigationOutcome.NOT_FOUND, null, CaseType.MISSING_PAYMENT, false,
                    "The provider has no record of this payment. A missing-payment case can be created.");
            case PaymentLookup.Unavailable unavailable -> new InvestigationDecision(
                    InvestigationOutcome.PROVIDER_UNAVAILABLE, null, null, true,
                    "The payment provider is unavailable, so the payment status is unknown. Please retry shortly.");
        };
    }

    private InvestigationDecision decideFound(ProviderPayment payment) {
        return switch (payment.status()) {
            case APPLIED -> payment.hasToken()
                    ? new InvestigationDecision(
                    InvestigationOutcome.APPLIED_TOKEN_AVAILABLE, payment.token(), null, false,
                    "The payment was applied. Share the existing token with the customer; no case is needed.")
                    : new InvestigationDecision(
                    InvestigationOutcome.APPLIED_TOKEN_MISSING, null, CaseType.PAYMENT_REVIEW, false,
                    "The payment was applied but no token was issued. A review case can be created.");
            case PENDING -> new InvestigationDecision(
                    InvestigationOutcome.PENDING, null, null, false,
                    "The payment is still pending with the provider. Advise the customer to wait; no case is needed yet.");
            case REVERSED -> new InvestigationDecision(
                    InvestigationOutcome.REVERSED, null, CaseType.PAYMENT_REVIEW, false,
                    "The payment was reversed, so no token is available. A review case can be created.");
        };
    }
}
