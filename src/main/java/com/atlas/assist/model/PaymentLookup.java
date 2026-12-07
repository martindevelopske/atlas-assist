package com.atlas.assist.model;


/**
 * The three things a provider call can tell us. Keeping "not found" and "unavailable" as
 * separate types makes it impossible to confuse an outage with a missing payment.
 */
public sealed interface PaymentLookup {

    record Found(ProviderPayment payment) implements PaymentLookup {
    }

    record NotFound() implements PaymentLookup {
    }

    record Unavailable() implements PaymentLookup {
    }
}
