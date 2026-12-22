package com.blinkit.flashsale.inventory.repository;

import com.blinkit.flashsale.inventory.entity.EvalUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EvalUserRepository extends JpaRepository<EvalUser, String> {

    Optional<EvalUser> findByToken(String token);
}