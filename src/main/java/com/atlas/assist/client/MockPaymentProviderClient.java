package com.atlas.assist.client;

import com.atlas.assist.exception.ProviderUnavailableException;
import com.atlas.assist.model.ProviderPayment;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Deterministic mock provider backed by a JSON file.
 * <ul>
 *   <li>A reference in the file returns that payment.</li>
 *   <li>A reference starting with {@value #UNAVAILABLE_PREFIX} simulates a provider outage.</li>
 *   <li>Any other reference is "not found".</li>
 * </ul>
 * Payments are keyed by tenant and account, so one tenant can never see another tenant's payment.
 */
@Component
public class MockPaymentProviderClient implements PaymentProviderClient {

    static final String UNAVAILABLE_PREFIX = "PAY-DOWN";

    private final Map<String, ProviderPayment> payments;

    public MockPaymentProviderClient(ObjectMapper objectMapper,
                                     @Value("${atlas.provider.data-file}") Resource dataFile) throws IOException {
        try (InputStream in = dataFile.getInputStream()) {
            List<ProviderPayment> loaded = objectMapper.readValue(in, new TypeReference<>() {
            });
            this.payments = loaded.stream()
                    .collect(Collectors.toUnmodifiableMap(
                            p -> key(p.tenantId(), p.accountNumber(), p.paymentReference()), Function.identity()));
        }
    }

    @Override
    public Optional<ProviderPayment> findPayment(String tenantId, String accountNumber, String paymentReference) {
        if (paymentReference.startsWith(UNAVAILABLE_PREFIX)) {
            throw new ProviderUnavailableException("Payment provider did not respond");
        }
        return Optional.ofNullable(payments.get(key(tenantId, accountNumber, paymentReference)));
    }

    private static String key(String tenantId, String accountNumber, String paymentReference) {
        return tenantId + "|" + accountNumber + "|" + paymentReference;
    }
}
