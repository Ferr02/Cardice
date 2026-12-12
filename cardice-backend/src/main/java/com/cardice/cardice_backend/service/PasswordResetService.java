package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.model.PasswordResetCode;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.AuthTokenRepository;
import com.cardice.cardice_backend.repository.DeviceTokenRepository;
import com.cardice.cardice_backend.repository.PasswordResetCodeRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Contrasenya oblidada: s'envia un codi de 6 xifres per correu i amb ell es pot triar una contrasenya nova. */
@Service
public class PasswordResetService {

    private static final Duration CODE_TTL = Duration.ofMinutes(15);
    private static final int MAX_ATTEMPTS = 5;
    // Tornar a demanar-lo abans d'este temps no fa res, perquè ningú puga omplir una bústia.
    private static final Duration MIN_BETWEEN_REQUESTS = Duration.ofSeconds(60);
    private static final String INVALID_CODE = "The code is incorrect or has expired";

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetCodeRepository codeRepository;
    private final AuthTokenRepository tokenRepository;
    private final DeviceTokenRepository deviceRepository;
    private final MailService mailService;

    public PasswordResetService(UserRepository userRepository, PasswordResetCodeRepository codeRepository,
                                AuthTokenRepository tokenRepository, DeviceTokenRepository deviceRepository,
                                MailService mailService) {
        this.userRepository = userRepository;
        this.codeRepository = codeRepository;
        this.tokenRepository = tokenRepository;
        this.deviceRepository = deviceRepository;
        this.mailService = mailService;
    }

    /** Acaba sempre igual, exista o no el compte, perquè no servisca per saber qui està registrat. */
    @Transactional
    public void request(String email) {
        Optional<User> found = userRepository.findByEmailIgnoreCase(email.trim());
        if (found.isEmpty()) {
            return;
        }
        User user = found.get();

        Optional<PasswordResetCode> previous = codeRepository.findByUser(user);
        if (previous.isPresent()) {
            if (previous.get().getCreatedAt().plus(MIN_BETWEEN_REQUESTS).isAfter(Instant.now())) {
                return;
            }
            codeRepository.delete(previous.get());
            codeRepository.flush();
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        codeRepository.save(new PasswordResetCode(user, encoder.encode(code), Instant.now().plus(CODE_TTL)));

        mailService.send(user.getEmail(), "Your Cardice password reset code",
                "Your code is: " + code + "\n\n"
                        + "It expires in " + CODE_TTL.toMinutes() + " minutes. "
                        + "If you didn't request it, ignore this message.");
    }

    /** Posa la contrasenya nova si el codi és correcte i tanca totes les sessions obertes. */
    // noRollbackFor: els intents fallits s'han de guardar encara que es responga amb error.
    @Transactional(noRollbackFor = ApiException.class)
    public void reset(String email, String code, String newPassword) {
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        User user = userRepository.findByEmailIgnoreCase(email.trim()).orElseThrow(PasswordResetService::invalid);
        PasswordResetCode entry = codeRepository.findByUser(user).orElseThrow(PasswordResetService::invalid);

        if (entry.getExpiresAt().isBefore(Instant.now())) {
            codeRepository.delete(entry);
            throw invalid();
        }
        if (!encoder.matches(code.trim(), entry.getCodeHash())) {
            entry.setAttempts(entry.getAttempts() + 1);
            if (entry.getAttempts() >= MAX_ATTEMPTS) {
                codeRepository.delete(entry);
            } else {
                codeRepository.save(entry);
            }
            throw invalid();
        }

        user.setPassword(encoder.encode(newPassword));
        userRepository.save(user);
        codeRepository.delete(entry);
        tokenRepository.deleteByUser(user);
        deviceRepository.deleteByUser(user);
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, INVALID_CODE);
    }
}
