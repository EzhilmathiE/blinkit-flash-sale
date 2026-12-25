package com.blinkit.flashsale.checkout.controller;

import com.blinkit.flashsale.checkout.domain.Order;
import com.blinkit.flashsale.checkout.domain.OrderStatus;
import com.blinkit.flashsale.checkout.repository.OrderRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ops")
public class OpsController {

    private final OrderRepository orderRepository;

    public OpsController(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @PostMapping("/ask")
    public ResponseEntity<Map<String, Object>> ask(@RequestBody(required = false) Map<String, Object> body) {
        String question = body == null ? "" : String.valueOf(body.getOrDefault("question", ""));
        int windowMinutes = 15;
        if (body != null && body.get("window_minutes") instanceof Number n) {
            windowMinutes = Math.max(1, Math.min(1440, n.intValue()));
        }

        Instant to = Instant.now();
        Instant from = to.minus(windowMinutes, ChronoUnit.MINUTES);

        long pending = orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.PENDING_PAYMENT, from, to);
        long confirmed = orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CONFIRMED, from, to);
        long cancelled = orderRepository.countByStatusAndCreatedAtBetween(OrderStatus.CANCELLED, from, to);
        long allInWindow = pending + confirmed + cancelled;

        List<Order> recentCancelled = orderRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(from, to)
                .stream().filter(o -> o.getStatus() == OrderStatus.CANCELLED).limit(10).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("question", question);
        out.put("window_minutes", windowMinutes);
        out.put("from", from.toString());
        out.put("to", to.toString());
        out.put("orders_in_window", allInWindow);
        out.put("pending_payment", pending);
        out.put("confirmed", confirmed);
        out.put("cancelled", cancelled);

        String answer;
        if (allInWindow == 0) {
            answer = "No orders in the last " + windowMinutes + " minutes. No checkout errors detected.";
        } else {
            double cancelRate = (double) cancelled / allInWindow;
            if (cancelRate > 0.5) {
                answer = "High cancellation rate (" + cancelled + "/" + allInWindow + ") in last " + windowMinutes
                        + "m. Likely causes: payment timeouts (60s), inventory confirm/release failures, or payment failure webhooks.";
            } else if (pending > 0 && confirmed == 0) {
                answer = "Orders created but not confirming. Check payment webhook delivery and MockPaymentProvider delay (1.5s).";
            } else {
                answer = "Checkout healthy: " + confirmed + " confirmed, " + cancelled + " cancelled out of " + allInWindow + " orders in last " + windowMinutes + "m.";
            }
        }
        out.put("answer", answer);

        List<Map<String, Object>> samples = recentCancelled.stream().map(o -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("order_id", o.getId().toString());
            m.put("status", o.getStatus().toString());
            m.put("created_at", o.getCreatedAt().toString());
            return m;
        }).toList();
        out.put("recent_cancelled_sample", samples);

        return ResponseEntity.ok(out);
    }
}