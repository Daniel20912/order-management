package com.danieloliveira.order_management.repository;

import com.danieloliveira.order_management.model.DeviceToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {
    Optional<DeviceToken> findFirstByOrderByIdAsc();
}
