package com.atlas.assist.client;

import com.atlas.assist.exception.ProviderUnavailableException;
import com.atlas.assist.model.ProviderPayment;
import java.util.Optional;

/** Boundary to the external payment provider (mocked in this project). */
public interface PaymentProviderClient {

    /**
     * @return the payment, or empty if the provider confirms it has no such payment
     * @throws ProviderUnavailableException if the provider can't be reached or fails
     */
    Optional<ProviderPayment> findPayment(String tenantId, String accountNumber, String paymentReference);
}
