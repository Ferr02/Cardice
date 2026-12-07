package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.AuthResponse;
import com.cardice.cardice_backend.dto.Dtos.LoginRequest;
import com.cardice.cardice_backend.dto.Dtos.MeDto;
import com.cardice.cardice_backend.dto.Dtos.RegisterRequest;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.model.AuthToken;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.AuthTokenRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {

    private static final Duration TOKEN_TTL = Duration.ofDays(30);
    private static final String BAD_CREDENTIALS = "Incorrect username or password";

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();
    // Hash fals per gastar el mateix temps quan l'usuari no existeix.
    private final String dummyHash = encoder.encode("no-such-user");

    private final UserRepository userRepository;
    private final AuthTokenRepository tokenRepository;

    public AuthService(UserRepository userRepository, AuthTokenRepository tokenRepository) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String username = req.username().trim();
        String email = req.email().trim();

        if (req.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        if (userRepository.findByUsernameIgnoreCase(username).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "This username is already taken");
        }
        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "This email is already registered");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(encoder.encode(req.password()));
        user.setDescription(clean(req.description()));
        user = userRepository.save(user);

        return new AuthResponse(createToken(user), MeDto.from(user));
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        String id = req.identifier().trim();
        User user = userRepository.findByUsernameIgnoreCase(id)
                .or(() -> userRepository.findByEmailIgnoreCase(id))
                .orElse(null);

        // Usuaris antics sense contrasenya no poden entrar.
        String hash = user != null && user.getPassword() != null ? user.getPassword() : dummyHash;
        boolean ok = encoder.matches(req.password(), hash);
        if (user == null || user.getPassword() == null || !ok) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, BAD_CREDENTIALS);
        }

        return new AuthResponse(createToken(user), MeDto.from(user));
    }

    @Transactional
    public void logout(String authorization) {
        String token = extractToken(authorization);
        if (token != null) {
            tokenRepository.deleteByTokenHash(hash(token));
        }
    }

    /** Retorna l'usuari del token o llança 401. */
    @Transactional
    public User authenticate(String authorization) {
        String token = extractToken(authorization);
        if (token == null) {
            throw unauthorized();
        }
        AuthToken stored = tokenRepository.findByTokenHash(hash(token)).orElseThrow(AuthService::unauthorized);
        if (stored.getCreatedAt().plus(TOKEN_TTL).isBefore(Instant.now())) {
            tokenRepository.delete(stored);
            throw unauthorized();
        }
        return stored.getUser();
    }

    private String createToken(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokenRepository.save(new AuthToken(hash(token), user));
        return token;
    }

    private static String extractToken(String header) {
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        String token = header.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in");
    }

    static String clean(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
