package com.danieloliveira.order_management.service;

import com.danieloliveira.order_management.model.DeviceToken;
import com.danieloliveira.order_management.repository.DeviceTokenRepository;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final DeviceTokenRepository deviceTokenRepository;

    public void send(String title, String body) {
        Optional<DeviceToken> deviceTokenOpt = deviceTokenRepository.findFirstByOrderByIdAsc();

        if (deviceTokenOpt.isEmpty()) {
            log.warn("Nenhum device token registrado ainda — notificação não enviada.");
            return;
        }

        String token = deviceTokenOpt.get().getToken();

        Message message = Message.builder()
                .setToken(token)
                .putData("title", title)
                .putData("body", body)
                .build();

        try {
            String response = FirebaseMessaging.getInstance().send(message);
            log.info("Notificação enviada com sucesso: {}", response);
        } catch (FirebaseMessagingException e) {
            log.error("Falha ao enviar notificação via Firebase", e);
        }

    }
}
