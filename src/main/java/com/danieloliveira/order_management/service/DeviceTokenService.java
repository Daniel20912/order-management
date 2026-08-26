package com.danieloliveira.order_management.service;

import com.danieloliveira.order_management.model.DeviceToken;
import com.danieloliveira.order_management.repository.DeviceTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class DeviceTokenService {

    private final DeviceTokenRepository deviceTokenRepository;

    @Transactional
    public void saveOrUpdate(String token) {
        DeviceToken deviceToken = deviceTokenRepository.findFirstByOrderByIdAsc()
                .orElseGet(DeviceToken::new);

        deviceToken.setToken(token);
        deviceToken.setAtualizadoEm(LocalDateTime.now());

        deviceTokenRepository.save(deviceToken);
    }
}
