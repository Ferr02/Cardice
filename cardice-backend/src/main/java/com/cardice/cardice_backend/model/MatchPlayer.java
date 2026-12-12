package com.cardice.cardice_backend.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class MatchPlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    private Match match;

    /** Either a registered user or a guest of the match creator. Exactly one of them is set. */
    @ManyToOne
    private User user;

    @ManyToOne
    private Guest guest;

    /** True when this player was a guest that has since been deleted. The score and position stay. */
    private boolean guestDeleted;

    /** True when this player was a user who has since deleted their account. The score and position stay. */
    private boolean userDeleted;

    /** Classificació final (1 = guanyador). */
    private Integer position;

    /** Puntuació opcional. */
    private Integer score;

    public MatchPlayer() {
    }

    public MatchPlayer(Integer id, User user, Integer position) {
        this.id = id;
        this.user = user;
        this.position = position;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public User getUser() { return user; }
    public Guest getGuest() { return guest; }
    public void setGuest(Guest guest) { this.guest = guest; }
    public boolean isGuestDeleted() { return guestDeleted; }
    public void setGuestDeleted(boolean guestDeleted) { this.guestDeleted = guestDeleted; }
    public boolean isUserDeleted() { return userDeleted; }
    public void setUserDeleted(boolean userDeleted) { this.userDeleted = userDeleted; }
    public void setUser(User user) { this.user = user; }

    /** A place that no longer belongs to anyone: a deleted guest or a deleted account. */
    public boolean isRemoved() { return user == null && guest == null; }

    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }

    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }
}
