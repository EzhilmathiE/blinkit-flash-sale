package com.blinkit.flashsale.common.dto;

import java.util.List;

/**
 * Test hook response for POST /api/eval/setup.
 * JSON: {"users":[{"id":"u1","token":"..."}]}
 */
public record EvalSetupResponse(List<UserToken> users) {

    public record UserToken(String id, String token) {
    }
}