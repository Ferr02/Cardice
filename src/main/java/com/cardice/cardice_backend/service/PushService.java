package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.model.DeviceToken;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.DeviceTokenRepository;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Envia notificacions push als mòbils d'uns usuaris amb Firebase Cloud Messaging. L'enviament va en segon pla i
 * un error ací mai trenca la petició que l'ha provocat. Sense el fitxer de clau, les notificacions queden apagades.
 */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);
    private static final int BATCH = 500; // Màxim de mòbils per crida a Firebase

    private final DeviceTokenRepository deviceRepository;
    private final String keyPath;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private FirebaseMessaging messaging; // null si no està configurat

    public PushService(DeviceTokenRepository deviceRepository,
                       @Value("${firebase.service-account-path:firebase-service-account.json}") String keyPath) {
        this.deviceRepository = deviceRepository;
        this.keyPath = keyPath;
    }

    @PostConstruct
    void init() {
        Path key = Path.of(keyPath);
        if (!Files.exists(key)) {
            log.warn("Notificacions push APAGADES: no hi ha clau de Firebase a {}", key.toAbsolutePath());
            return;
        }
        try (InputStream in = Files.newInputStream(key)) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(in)).build();
            FirebaseApp app = FirebaseApp.getApps().isEmpty()
                    ? FirebaseApp.initializeApp(options) : FirebaseApp.getInstance();
            messaging = FirebaseMessaging.getInstance(app);
            log.info("Notificacions push ENCESES");
        } catch (IOException | RuntimeException e) {
            log.error("Notificacions push APAGADES: la clau de Firebase no es pot usar ({})", e.getMessage());
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    /**
     * Avisa estos usuaris en tots els seus mòbils. {@code channel} és el canal de notificació d'Android.
     * Si hi ha una transacció oberta, només s'envia quan s'ha guardat.
     */
    public void send(Collection<User> users, String title, String body, String channel) {
        if (messaging == null || users.isEmpty()) {
            return;
        }
        List<User> wanted = users.stream().filter(u -> u.wantsNotificationsOn(channel)).toList();
        if (wanted.isEmpty()) {
            return;
        }
        List<String> tokens = deviceRepository.findByUserIn(wanted).stream().map(DeviceToken::getToken).toList();
        if (tokens.isEmpty()) {
            return;
        }
        Runnable delivery = () -> executor.submit(() -> deliver(tokens, title, body, channel));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    delivery.run();
                }
            });
        } else {
            delivery.run();
        }
    }

    private void deliver(List<String> tokens, String title, String body, String channel) {
        try {
            for (int from = 0; from < tokens.size(); from += BATCH) {
                List<String> chunk = tokens.subList(from, Math.min(from + BATCH, tokens.size()));
                MulticastMessage message = MulticastMessage.builder()
                        .addAllTokens(chunk)
                        .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                        .putData("type", channel)
                        .setAndroidConfig(AndroidConfig.builder()
                                .setPriority(AndroidConfig.Priority.HIGH)
                                .setNotification(AndroidNotification.builder().setChannelId(channel).build())
                                .build())
                        .build();
                BatchResponse result = messaging.sendEachForMulticast(message);
                log.info("Push '{}': {} enviades, {} fallides",
                        title, result.getSuccessCount(), result.getFailureCount());
                forgetDeadTokens(chunk, result);
            }
        } catch (Exception e) {
            log.warn("Could not send the notification: {}", e.getMessage());
        }
    }

    /** Si l'app s'ha desinstal·lat, Firebase ja no troba el mòbil: n'oblidem el token. */
    private void forgetDeadTokens(List<String> chunk, BatchResponse result) {
        List<SendResponse> responses = result.getResponses();
        for (int i = 0; i < responses.size(); i++) {
            SendResponse r = responses.get(i);
            if (r.isSuccessful() || r.getException() == null) {
                continue;
            }
            log.warn("Push failed: {}", r.getException().getMessage());
            if (r.getException().getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED) {
                deviceRepository.deleteByToken(chunk.get(i));
            }
        }
    }
}
