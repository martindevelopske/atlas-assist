package com.atlas.voice.atlas;

import com.fasterxml.jackson.databind.JsonNode;

/** HTTP status plus the parsed JSON body (a MissingNode if the body was empty or not JSON). */
public record ApiResponse(int status, JsonNode body) {

    public boolean isSuccess() {
        return status >= 200 && status < 300;
    }
}
