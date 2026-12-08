package com.atlas.voice.agent;

import java.util.List;
import java.util.Map;

/** The tools the model may call. Every rule about what they may do is enforced in CallTools, not here. */
public final class AgentTools {

    public static final String INVESTIGATE_PAYMENT = "investigate_payment";
    public static final String CREATE_SUPPORT_CASE = "create_support_case";
    public static final String END_CALL = "end_call";

    private AgentTools() {
    }

    public static List<Map<String, Object>> declarations() {
        return List.of(
                Map.of(
                        "name", INVESTIGATE_PAYMENT,
                        "description", "Look up the status of a customer's payment. Call this only after the caller "
                                + "has confirmed both values you read back to them.",
                        "parameters", Map.of(
                                "type", "OBJECT",
                                "properties", Map.of(
                                        "accountNumber", Map.of("type", "STRING",
                                                "description", "Account number in upper case with dashes, e.g. ACC-KE-1001"),
                                        "paymentReference", Map.of("type", "STRING",
                                                "description", "Payment reference in upper case with dashes, e.g. PAY-APPLIED-001")),
                                "required", List.of("accountNumber", "paymentReference"))),
                Map.of(
                        "name", CREATE_SUPPORT_CASE,
                        "description", "Open a support case for the payment that was just investigated. Only call this "
                                + "after offering the case and hearing the caller clearly agree.",
                        "parameters", Map.of(
                                "type", "OBJECT",
                                "properties", Map.of(
                                        "notes", Map.of("type", "STRING",
                                                "description", "One or two sentences describing the caller's problem")),
                                "required", List.of("notes"))),
                Map.of(
                        "name", END_CALL,
                        "description", "Hang up. Call this after you have said goodbye.",
                        "parameters", Map.of("type", "OBJECT", "properties", Map.of())));
    }
}
