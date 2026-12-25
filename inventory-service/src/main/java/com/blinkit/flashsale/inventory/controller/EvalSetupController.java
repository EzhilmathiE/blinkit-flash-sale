package com.blinkit.flashsale.inventory.controller;

import com.blinkit.flashsale.common.dto.EvalSetupRequest;
import com.blinkit.flashsale.common.dto.EvalSetupResponse;
import com.blinkit.flashsale.inventory.entity.EvalUser;
import com.blinkit.flashsale.inventory.entity.InventoryStock;
import com.blinkit.flashsale.inventory.repository.EvalUserRepository;
import com.blinkit.flashsale.inventory.repository.InventoryStockRepository;
import com.blinkit.flashsale.inventory.service.InventoryOutboxWriter;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/eval")
public class EvalSetupController {

    private final InventoryStockRepository stockRepository;
    private final EvalUserRepository userRepository;
    private final InventoryOutboxWriter outboxWriter;
    private final boolean setupEnabled;

    public EvalSetupController(InventoryStockRepository stockRepository,
                               EvalUserRepository userRepository,
                               InventoryOutboxWriter outboxWriter,
                               @Value("${app.eval-setup-enabled}") boolean setupEnabled) {
        this.stockRepository = stockRepository;
        this.userRepository = userRepository;
        this.outboxWriter = outboxWriter;
        this.setupEnabled = setupEnabled;
    }

    @PostMapping("/setup")
    @Transactional
    public ResponseEntity<EvalSetupResponse> setup(@RequestBody EvalSetupRequest request) {
        if (!setupEnabled) {
            return ResponseEntity.notFound().build();
        }

        if (request.storeId() == null || request.storeId().isBlank()
                || request.productId() == null || request.productId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (request.stock() < 0) {
            return ResponseEntity.badRequest().build();
        }

        Instant now = Instant.now();
        int updated = stockRepository.resetStock(
                request.storeId(), request.productId(), request.stock(), now);

        if (updated == 0) {
            InventoryStock stock = new InventoryStock(
                    request.storeId(), request.productId(), request.stock());
            stockRepository.save(stock);
        }
        stockRepository.flush();

        outboxWriter.writeStockEvent(
                "STOCK_SET", null, request.storeId(), request.productId(),
                request.stock(), "SET");

        List<String> userIds = parseUserIds(request.users());

        List<EvalSetupResponse.UserToken> result = new ArrayList<>();
        for (String userId : userIds) {
            EvalUser user = userRepository.findById(userId)
                    .orElseGet(() -> userRepository.save(
                            new EvalUser(userId, "tok_" + UUID.randomUUID())));
            result.add(new EvalSetupResponse.UserToken(user.getUserId(), user.getToken()));
        }

        return ResponseEntity.ok(new EvalSetupResponse(result));
    }

    private List<String> parseUserIds(JsonNode usersNode) {
        List<String> ids = new ArrayList<>();
        if (usersNode == null || usersNode.isNull()) {
            return ids;
        }
        if (usersNode.isInt()) {
            int count = usersNode.asInt();
            for (int i = 1; i <= count; i++) {
                ids.add("u_" + i);
            }
        } else if (usersNode.isArray()) {
            for (JsonNode item : usersNode) {
                if (item != null && !item.isNull()) {
                    ids.add(item.asText());
                }
            }
        }
        return ids;
    }
}