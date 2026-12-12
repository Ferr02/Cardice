package com.cardice.cardice_backend.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** A user asking the owner of a guest to hand that guest's matches over to their account. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"guest_id", "claimant_id"}))
public class GuestClaim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private Guest guest;

    @ManyToOne(optional = false, fetch = FetchType.EAGER)
    private User claimant;

    private Instant createdAt = Instant.now();

    public GuestClaim() {
    }

    public GuestClaim(Guest guest, User claimant) {
        this.guest = guest;
        this.claimant = claimant;
    }

    public Integer getId() { return id; }
    public Guest getGuest() { return guest; }
    public User getClaimant() { return claimant; }
    public Instant getCreatedAt() { return createdAt; }
}
