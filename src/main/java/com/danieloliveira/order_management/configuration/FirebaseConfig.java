package com.danieloliveira.order_management.configuration;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Base64;

@Configuration
public class FirebaseConfig {

    @Value("${firebase.credentials.path:}")
    private String credenciaisPath;

    @Value("${firebase.credentials.base64:}")
    private String credenciaisBase64;

    @PostConstruct
    public void inicializar() throws IOException {
        GoogleCredentials credentials;

        if (!credenciaisBase64.isBlank()) {
            // produção: variável de ambiente com o conteúdo em Base64
            byte[] decodificado = Base64.getDecoder().decode(credenciaisBase64);
            credentials = GoogleCredentials.fromStream(new ByteArrayInputStream(decodificado));
        } else {
            // local: caminho para o arquivo JSON no sistema de arquivos
            credentials = GoogleCredentials.fromStream(new FileInputStream(credenciaisPath));
        }

        FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(credentials)
                .build();

        if (FirebaseApp.getApps().isEmpty())
            FirebaseApp.initializeApp(options);
    }
}
