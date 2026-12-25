package com.blinkit.flashsale.checkout.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Locale;

@Component
public class SignatureVerifier {

    private final String secret;
    private final long maxSkewSeconds;

    public SignatureVerifier(@Value("${app.payment.webhook-secret}") String secret,
                             @Value("${app.payment.webhook-max-skew-seconds:300}") long maxSkewSeconds) {
        this.secret = secret;
        this.maxSkewSeconds = maxSkewSeconds;
    }

    public void verify(String signatureHeader, byte[] rawBody) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "missing X-Signature header");
        }
        String timestampText = null;
        String v1 = null;
        for (String part : signatureHeader.split(",")) {
            String p = part.trim();
            if (p.startsWith("t=")) {
                timestampText = p.substring(2);
            } else if (p.startsWith("v1=")) {
                v1 = p.substring(3);
            }
        }
        if (timestampText == null || v1 == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid X-Signature format");
        }
        long timestamp;
        try {
            timestamp = Long.parseLong(timestampText);
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid timestamp in X-Signature");
        }
        long now = Instant.now().getEpochSecond();
        if (Math.abs(now - timestamp) > maxSkewSeconds) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "stale signature timestamp");
        }
        String raw = new String(rawBody, StandardCharsets.UTF_8);
        String expected = SignatureSupport.hmacSha256Hex(secret, timestamp + "." + raw);
        boolean match = MessageDigest.isEqual(
                expected.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8),
                v1.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)
        );
        if (!match) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "invalid signature");
        }
    }
}