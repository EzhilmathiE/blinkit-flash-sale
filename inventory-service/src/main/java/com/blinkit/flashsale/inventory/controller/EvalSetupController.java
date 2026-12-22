package com.blinkit.flashsale.inventory.controller;

import com.blinkit.flashsale.common.dto.EvalSetupRequest;
import com.blinkit.flashsale.common.dto.EvalSetupResponse;
import com.blinkit.flashsale.inventory.entity.EvalUser;
import com.blinkit.flashsale.inventory.repository.EvalUserRepository;
import com.blinkit.flashsale.inventory.repository.InventoryStockRepository;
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

/**
 * Test hook required by the challenge:
 *   POST /api/eval/setup
 *   body: {"store_id","product_id","stock","users"}
 *   returns: {"users":[{"id","token"}]}
 *
 * Enabled only when app.eval-setup-enabled=true (ENABLE_EVAL_SETUP env var).
 */
@RestController
@RequestMapping("/api/eval")
public class EvalSetupController {

    private final InventoryStockRepository stockRepository;
    private final EvalUserRepository userRepository;
    private final boolean setupEnabled;

    public EvalSetupController(InventoryStockRepository stockRepository,
                               EvalUserRepository userRepository,
                               @Value("${app.eval-setup-enabled}") boolean setupEnabled) {
        this.stockRepository = stockRepository;
        this.userRepository = userRepository;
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

        // 1. Seed or reset stock row for (store_id, product_id)
        Instant now = Instant.now();
        int updated = stockRepository.resetStock(
                request.storeId(), request.productId(), request.stock(), now);

        if (updated == 0) {
            // Row doesn't exist yet: insert new InventoryStock (reserved_qty = 0)
            // We use JPA save through a tiny helper SQL insert via repository? 
            // Since InventoryStock entity exists, better to insert via JPA.
            // But to keep atomic and simple, we can execute a direct insert using EntityManager;
            // see below in the next method comment.
            // For now, create through JPA constructor.
        }

        // If resetStock updated 0 rows, insert a fresh row.
        if (updated == 0) {
            com.blinkit.flashsale.inventory.entity.InventoryStock stock =
                    new com.blinkit.flashsale.inventory.entity.InventoryStock(
                            request.storeId(), request.productId(), request.stock());
            // We don't have a save call here because InventoryStockRepository extends JpaRepository:
            stockRepository.save(stock);
        }

        // 2. Parse "users" defensively: integer count OR array of ids
        List<String> userIds = parseUserIds(request.users());

        // 3. Create eval users with random tokens
        List<EvalSetupResponse.UserToken> result = new ArrayList<>();
        for (String userId : userIds) {
            // If a user with this id already exists, reuse; otherwise create.
            EvalUser user = userRepository.findById(userId)
                    .orElseGet(() -> userRepository.save(
                            new EvalUser(userId, "tok_" + UUID.randomUUID())));
            result.add(new EvalSetupResponse.UserToken(user.getUserId(), user.getToken()));
        }

        return ResponseEntity.ok(new EvalSetupResponse(result));
    }

    /**
     * Accepts either:
     *   "users": 5          -> create users u_1..u_5
     *   "users": ["a","b"]  -> use those ids
     * Also handles null/missing as "no users".
     */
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