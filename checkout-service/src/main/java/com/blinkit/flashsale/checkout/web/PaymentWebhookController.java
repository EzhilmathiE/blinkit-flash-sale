package com.blinkit.flashsale.checkout.web;

import com.blinkit.flashsale.checkout.service.WebhookService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private final WebhookService webhookService;

    public PaymentWebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping("/webhook")
    public Map<String, Object> webhook(
            @RequestHeader(value = "X-Signature", required = false) String signature,
            @RequestBody byte[] rawBody) {
        webhookService.handle(signature, rawBody);
        return Map.of("received", true);
    }
}