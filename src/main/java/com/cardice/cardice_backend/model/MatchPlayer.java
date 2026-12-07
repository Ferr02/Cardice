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

    @ManyToOne
    private User user;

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
    public void setUser(User user) { this.user = user; }

    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }

    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }

    public Match getMatch() { return match; }
    public void setMatch(Match match) { this.match = match; }
}
