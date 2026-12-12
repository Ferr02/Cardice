package com.cardice.cardice_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.time.Instant;

/**
 * A person who plays but has no account. It belongs to whoever created it: only the owner sees it in
 * their Friends tab and can put it in their matches. The other players of a match see it marked as guest.
 */
@Entity
public class Guest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 30)
    private String name;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User owner;

    private Instant createdAt = Instant.now();

    /** SHA-256 of the current invitation code, and when it stops working. Null if there is none. */
    @Column(length = 64)
    private String inviteHash;

    private Instant inviteExpiresAt;

    public Guest() {
    }

    public Guest(String name, User owner) {
        this.name = name;
        this.owner = owner;
    }

    public Integer getId() { return id; }
    public String getName() { return name; }
    public User getOwner() { return owner; }
    public Instant getCreatedAt() { return createdAt; }
    public String getInviteHash() { return inviteHash; }
    public Instant getInviteExpiresAt() { return inviteExpiresAt; }

    public void setInvite(String hash, Instant expiresAt) {
        this.inviteHash = hash;
        this.inviteExpiresAt = expiresAt;
    }
}
