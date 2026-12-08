package com.atlas.voice.call;

import com.atlas.voice.agent.AgentTools;
import com.atlas.voice.atlas.ApiResponse;
import com.atlas.voice.atlas.AtlasApi;
import com.atlas.voice.atlas.AtlasUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Runs the model's tool calls for one phone call and enforces the rules the prompt only asks for:
 * values must have actually been said by the caller and match the API's formats, results come only from
 * the Atlas API, a case needs an eligible investigation and the caller's spoken "yes", and repeated bad
 * input ends the call.
 */
public final class CallTools {

    private static final Logger log = LoggerFactory.getLogger(CallTools.class);

    private static final Pattern YES = Pattern.compile(
            "\\b(yes|yeah|yep|yup|sure|ok|okay|please|go ahead|do it|correct|confirm|alright|all right)\\b");
    private static final Pattern NO = Pattern.compile(
            "\\b(no|nope|don't|do not|not now|never mind|cancel)\\b");

    private static final String SERVICE_UNAVAILABLE_INSTRUCTION =
            "Tell the caller the payment system cannot be reached right now and ask them to try again later. "
                    + "Do not guess the payment status.";

    private final AtlasApi atlas;
    private final int maxInvalidAttempts;

    /** Guards the transcript, which the model's receive thread updates while a tool call may be running. */
    private final Object speechLock = new Object();

    private Investigation lastInvestigation;
    private int invalidAttempts;
    private final StringBuilder lastCallerUtterance = new StringBuilder();
    private final StringBuilder everythingCallerSaid = new StringBuilder();
    private boolean agentSpokeSinceCaller;

    public CallTools(AtlasApi atlas, int maxInvalidAttempts) {
        this.atlas = atlas;
        this.maxInvalidAttempts = maxInvalidAttempts;
    }

    private record Investigation(UUID id, String outcome, boolean caseEligible) {
    }

    /** Transcript of the caller's speech, used to check they actually agreed to a case. */
    public void callerSaid(String text) {
        synchronized (speechLock) {
            if (agentSpokeSinceCaller) {
                lastCallerUtterance.setLength(0);
                agentSpokeSinceCaller = false;
            }
            lastCallerUtterance.append(text);
            everythingCallerSaid.append(' ').append(text);
        }
    }

    public void agentSpoke() {
        synchronized (speechLock) {
            agentSpokeSinceCaller = true;
        }
    }

    public synchronized ToolResult handle(String name, JsonNode args) {
        return switch (name) {
            case AgentTools.INVESTIGATE_PAYMENT -> investigate(args);
            case AgentTools.CREATE_SUPPORT_CASE -> createCase(args);
            case AgentTools.END_CALL -> new ToolResult(Map.of("status", "OK"), true);
            default -> ToolResult.reply(Map.of("status", "ERROR", "instruction", "That tool does not exist."));
        };
    }

    private ToolResult investigate(JsonNode args) {
        String account = SpokenInput.normalize(args.path("accountNumber").asText(""));
        String reference = SpokenInput.normalize(args.path("paymentReference").asText(""));
        if (!SpokenInput.isAccountNumber(account)) {
            return invalidInput("The account number was not clear. Ask the caller to repeat it slowly, character by character.");
        }
        if (!SpokenInput.isPaymentReference(reference)) {
            return invalidInput("The payment reference was not clear. Ask the caller to repeat it slowly, character by character.");
        }
        // The model must not fill in values the caller never gave.
        if (!wasSaidByCaller(account)) {
            return invalidInput("The caller has not said that account number. Ask them for their account number.");
        }
        if (!wasSaidByCaller(reference)) {
            return invalidInput("The caller has not given that payment reference yet. Ask them for it and wait for "
                    + "their answer before investigating.");
        }

        ApiResponse response;
        try {
            response = atlas.investigate(account, reference);
        } catch (AtlasUnavailableException e) {
            log.warn("Investigation failed for account {}: {}", SpokenInput.mask(account), e.getMessage());
            return ToolResult.reply(Map.of("status", "SERVICE_UNAVAILABLE", "instruction", SERVICE_UNAVAILABLE_INSTRUCTION));
        }

        if (response.status() == 404) {
            return invalidInput("No account with that number exists for this service. Read back the number you used "
                    + "and ask the caller to check it.");
        }
        if (!response.isSuccess()) {
            return invalidInput("The details were rejected as invalid. Ask the caller to repeat them.");
        }

        JsonNode body = response.body();
        lastInvestigation = new Investigation(
                UUID.fromString(body.path("investigationId").asText()),
                body.path("outcome").asText(),
                body.path("caseEligible").asBoolean(false));
        invalidAttempts = 0;
        log.info("Investigated account {} reference {}: {}", SpokenInput.mask(account), reference, lastInvestigation.outcome());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "OK");
        result.put("outcome", lastInvestigation.outcome());
        result.put("message", body.path("message").asText());
        result.put("caseEligible", lastInvestigation.caseEligible());
        if (body.hasNonNull("eligibleCaseType")) {
            result.put("eligibleCaseType", body.get("eligibleCaseType").asText());
        }
        if (body.hasNonNull("token")) {
            result.put("token", body.get("token").asText());
        }
        result.put("retryable", body.path("retryable").asBoolean(false));
        return ToolResult.reply(result);
    }

    private ToolResult createCase(JsonNode args) {
        if (lastInvestigation == null) {
            return ToolResult.reply(Map.of("status", "NOT_ALLOWED",
                    "instruction", "Investigate the payment first: ask for the account number and payment reference."));
        }
        if (!lastInvestigation.caseEligible()) {
            return ToolResult.reply(Map.of("status", "NOT_ALLOWED",
                    "instruction", "A support case cannot be opened for outcome " + lastInvestigation.outcome()
                            + ". Explain this to the caller."));
        }
        if (!callerConfirmed()) {
            return ToolResult.reply(Map.of("status", "CONFIRMATION_REQUIRED",
                    "instruction", "Ask the caller if they want a support case opened and wait for a clear yes."));
        }

        String notes = args.path("notes").asText("").strip();
        if (notes.isEmpty()) {
            notes = "Opened by phone after payment investigation (" + lastInvestigation.outcome() + ").";
        }
        if (notes.length() > 1000) {
            notes = notes.substring(0, 1000);
        }
        // One key per investigation: if the model retries, the API returns the same case instead of a duplicate.
        String idempotencyKey = "voice-" + lastInvestigation.id();

        ApiResponse response;
        try {
            response = atlas.createCase(lastInvestigation.id(), notes, idempotencyKey);
        } catch (AtlasUnavailableException e) {
            log.warn("Case creation failed for investigation {}: {}", lastInvestigation.id(), e.getMessage());
            return ToolResult.reply(Map.of("status", "SERVICE_UNAVAILABLE",
                    "instruction", "Tell the caller the case could not be opened right now and ask them to try again later."));
        }

        if (response.status() == 409) {
            return ToolResult.reply(Map.of("status", "ALREADY_EXISTS",
                    "instruction", "A support case already exists for this payment. Tell the caller it is already being handled."));
        }
        if (!response.isSuccess()) {
            return ToolResult.reply(Map.of("status", "NOT_ALLOWED",
                    "instruction", "The case could not be opened. Apologise and suggest contacting support another way."));
        }

        String caseId = response.body().path("id").asText();
        log.info("Opened case {} for investigation {}", caseId, lastInvestigation.id());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "OK");
        result.put("caseReference", caseId.substring(Math.max(0, caseId.length() - 6)).toUpperCase(Locale.ROOT));
        result.put("caseType", response.body().path("caseType").asText());
        result.put("caseStatus", response.body().path("status").asText());
        return ToolResult.reply(result);
    }

    private ToolResult invalidInput(String instruction) {
        invalidAttempts++;
        if (invalidAttempts >= maxInvalidAttempts) {
            return ToolResult.reply(Map.of("status", "TOO_MANY_ATTEMPTS",
                    "instruction", "Apologise that you could not find the details, suggest the caller checks their SMS "
                            + "receipt and calls back, say goodbye, then call end_call."));
        }
        return ToolResult.reply(Map.of("status", "INVALID_INPUT", "instruction", instruction));
    }

    /** True when the value appears in the transcript of the caller's speech (ignoring spaces and dashes). */
    private boolean wasSaidByCaller(String value) {
        String transcript;
        synchronized (speechLock) {
            transcript = everythingCallerSaid.toString();
        }
        String heard = SpokenInput.normalize(transcript).replace("-", "");
        return heard.contains(value.replace("-", ""));
    }

    private boolean callerConfirmed() {
        String said;
        synchronized (speechLock) {
            said = lastCallerUtterance.toString().toLowerCase(Locale.ROOT);
        }
        return YES.matcher(said).find() && !NO.matcher(said).find();
    }
}
