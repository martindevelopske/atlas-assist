package com.atlas.voice.call;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static com.atlas.voice.call.FakeAtlas.JSON;
import static org.assertj.core.api.Assertions.assertThat;

class CallToolsTest {

    private final UUID investigationId = UUID.randomUUID();
    private FakeAtlas atlas;
    private CallTools tools;

    @BeforeEach
    void setUp() {
        atlas = new FakeAtlas();
        tools = new CallTools(atlas, 3);
    }

    private static JsonNode args(String json) {
        try {
            return JSON.readTree(json);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    private ToolResult investigate(String account, String reference) {
        return tools.handle("investigate_payment",
                args("{\"accountNumber\":\"%s\",\"paymentReference\":\"%s\"}".formatted(account, reference)));
    }

    private ToolResult createCase() {
        return tools.handle("create_support_case", args("{\"notes\":\"No unlock token received\"}"));
    }

    private void eligibleInvestigation() {
        atlas.investigateResponse = FakeAtlas.investigation(investigationId, "APPLIED_TOKEN_MISSING", true, null);
        tools.callerSaid("My account is ACC-KE-1001 and the reference is PAY-NOTOKEN-002.");
        investigate("ACC-KE-1001", "PAY-NOTOKEN-002");
    }

    @Test
    void investigationReturnsOnlyWhatTheApiSaid() {
        atlas.investigateResponse = FakeAtlas.investigation(investigationId, "APPLIED_TOKEN_AVAILABLE", false, "4821-7730-1195");
        tools.callerSaid("it's A C C dash K E dash one zero zero one, and pay applied zero zero one");

        Map<String, Object> result = investigate("acc dash ke dash 1001", "pay-applied-001").response();

        assertThat(atlas.investigations).containsExactly("ACC-KE-1001|PAY-APPLIED-001");
        assertThat(result).containsEntry("status", "OK")
                .containsEntry("outcome", "APPLIED_TOKEN_AVAILABLE")
                .containsEntry("token", "4821-7730-1195")
                .containsEntry("caseEligible", false);
    }

    @Test
    void refusesValuesTheCallerNeverSaid() {
        tools.callerSaid("My account number is ACC-KE-1001.");

        Map<String, Object> result = investigate("ACC-KE-1001", "PAY-NOTOKEN-002").response();

        assertThat(result).containsEntry("status", "INVALID_INPUT");
        assertThat((String) result.get("instruction")).contains("payment reference");
        assertThat(atlas.investigations).isEmpty();
    }

    @Test
    void invalidInputNeverReachesTheApi() {
        Map<String, Object> result = investigate("A/", "PAY-APPLIED-001").response();

        assertThat(result).containsEntry("status", "INVALID_INPUT");
        assertThat(atlas.investigations).isEmpty();
    }

    @Test
    void repeatedBadInputEndsTheConversation() {
        atlas.investigateResponse = FakeAtlas.response(404, "{\"title\":\"Not found\"}");
        tools.callerSaid("ACC-XX-0001, ACC-XX-0002, ACC-XX-0003, reference PAY-1");

        investigate("ACC-XX-0001", "PAY-1");
        investigate("ACC-XX-0002", "PAY-1");
        Map<String, Object> third = investigate("ACC-XX-0003", "PAY-1").response();

        assertThat(third).containsEntry("status", "TOO_MANY_ATTEMPTS");
        assertThat((String) third.get("instruction")).contains("end_call");
    }

    @Test
    void apiOutageIsReportedAsUnavailableNotAsAMissingPayment() {
        atlas.unavailable = true;
        tools.callerSaid("ACC-KE-1001 PAY-APPLIED-001");

        Map<String, Object> result = investigate("ACC-KE-1001", "PAY-APPLIED-001").response();

        assertThat(result).containsEntry("status", "SERVICE_UNAVAILABLE").doesNotContainKey("outcome");
    }

    @Test
    void caseRequiresAnInvestigationFirst() {
        tools.callerSaid("yes please");

        assertThat(createCase().response()).containsEntry("status", "NOT_ALLOWED");
        assertThat(atlas.idempotencyKeys).isEmpty();
    }

    @Test
    void caseRequiresAnEligibleOutcome() {
        atlas.investigateResponse = FakeAtlas.investigation(investigationId, "PENDING", false, null);
        tools.callerSaid("ACC-KE-1001 PAY-PENDING-003");
        investigate("ACC-KE-1001", "PAY-PENDING-003");
        tools.callerSaid("yes");

        assertThat(createCase().response()).containsEntry("status", "NOT_ALLOWED");
        assertThat(atlas.idempotencyKeys).isEmpty();
    }

    @Test
    void caseRequiresTheCallerToSayYes() {
        eligibleInvestigation();
        tools.agentSpoke();
        tools.callerSaid("no, not now");

        assertThat(createCase().response()).containsEntry("status", "CONFIRMATION_REQUIRED");
        assertThat(atlas.idempotencyKeys).isEmpty();
    }

    @Test
    void onlyTheCallersLatestAnswerCounts() {
        eligibleInvestigation();
        tools.callerSaid("yes that's my account");
        tools.agentSpoke();
        tools.callerSaid("hmm what");

        assertThat(createCase().response()).containsEntry("status", "CONFIRMATION_REQUIRED");
    }

    @Test
    void confirmedCaseUsesOneIdempotencyKeyPerInvestigation() {
        eligibleInvestigation();
        atlas.createResponse = FakeAtlas.response(201,
                "{\"id\":\"" + UUID.randomUUID() + "\",\"caseType\":\"PAYMENT_REVIEW\",\"status\":\"OPEN\"}");
        tools.agentSpoke();
        tools.callerSaid("Yes please, go ahead.");

        Map<String, Object> first = createCase().response();
        Map<String, Object> retry = createCase().response();

        assertThat(first).containsEntry("status", "OK").containsEntry("caseType", "PAYMENT_REVIEW");
        assertThat((String) first.get("caseReference")).hasSize(6);
        assertThat(retry).containsEntry("status", "OK");
        assertThat(atlas.idempotencyKeys).containsExactly("voice-" + investigationId, "voice-" + investigationId);
    }

    @Test
    void existingCaseIsReportedAsAlreadyHandled() {
        eligibleInvestigation();
        atlas.createResponse = FakeAtlas.response(409, "{\"title\":\"Conflict\"}");
        tools.callerSaid("yes");

        assertThat(createCase().response()).containsEntry("status", "ALREADY_EXISTS");
    }

    @Test
    void endCallAsksTheBridgeToHangUp() {
        assertThat(tools.handle("end_call", args("{}")).endCall()).isTrue();
        assertThat(tools.handle("investigate_payment", args("{}")).endCall()).isFalse();
    }

    @Test
    void unknownToolIsRejected() {
        assertThat(tools.handle("transfer_money", args("{}")).response()).containsEntry("status", "ERROR");
    }
}
