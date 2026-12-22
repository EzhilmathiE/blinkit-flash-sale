package com.blinkit.flashsale.inventory.service;

import com.blinkit.flashsale.inventory.entity.EvalUser;
import com.blinkit.flashsale.inventory.repository.EvalUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Extracts the bearer token from Authorization: Bearer <token>
 * and returns the user id from eval_users.
 * Throws 401 if missing or unknown.
 */
@Service
public class BearerAuthService {

    private final EvalUserRepository userRepository;

    public BearerAuthService(EvalUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public String requireUserId(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing bearer token");
        }
        String token = authorizationHeader.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Empty bearer token");
        }

        EvalUser user = userRepository.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Unknown bearer token"));

        return user.getUserId();
    }
}