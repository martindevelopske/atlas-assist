package com.atlas.voice.call;

import java.util.Map;

/** What to send back to the model for a tool call, and whether the bridge should hang up after it speaks. */
public record ToolResult(Map<String, Object> response, boolean endCall) {

    static ToolResult reply(Map<String, Object> response) {
        return new ToolResult(response, false);
    }
}
