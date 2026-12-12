package com.cardice.cardice_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.time.Instant;

/** Sessió d'un usuari. Es guarda el hash SHA-256 del token, no el token. */
@Entity
public class AuthToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(unique = true, nullable = false, length = 64)
    private String tokenHash;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private User user;

    private Instant createdAt = Instant.now();

    public AuthToken() {
    }

    public AuthToken(String tokenHash, User user) {
        this.tokenHash = tokenHash;
        this.user = user;
    }

    public Integer getId() { return id; }
    public String getTokenHash() { return tokenHash; }
    public User getUser() { return user; }
    public Instant getCreatedAt() { return createdAt; }
}
