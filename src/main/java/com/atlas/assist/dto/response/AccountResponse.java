package com.atlas.assist.dto.response;

import com.atlas.assist.entity.CustomerAccount;
import com.atlas.assist.util.Masking;


/** Account details for a support agent. The phone number is masked; agents don't need it in full. */
public record AccountResponse(
        String accountNumber,
        String customerName,
        String maskedPhoneNumber,
        String product,
        String status) {

    public static AccountResponse from(CustomerAccount account) {
        return new AccountResponse(
                account.getAccountNumber(),
                account.getCustomerName(),
                Masking.maskTail(account.getPhoneNumber()),
                account.getProduct(),
                account.getStatus());
    }
}
