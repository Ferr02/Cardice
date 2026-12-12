package com.cardice.cardice_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;

import java.util.HashSet;
import java.util.Set;

@Entity
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(unique = true, nullable = false)
    private String email;

    /** Hash BCrypt de la contrasenya (mai la contrasenya en clar). */
    private String password;

    @Column(length = 500)
    private String description;

    /** Notification preferences. Null (accounts created before they existed) means "on". */
    private Boolean notifyMatches;
    private Boolean notifyFriends;

    /** Col·lecció de jocs de l'usuari. */
    @ManyToMany
    @JoinTable(name = "user_games",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "game_id"))
    private Set<Game> games = new HashSet<>();

    public User() {
    }

    public User(Integer id, String username, String email) {
        this.id = id;
        this.username = username;
        this.email = email;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isNotifyMatches() { return !Boolean.FALSE.equals(notifyMatches); }
    public void setNotifyMatches(boolean notifyMatches) { this.notifyMatches = notifyMatches; }

    public boolean isNotifyFriends() { return !Boolean.FALSE.equals(notifyFriends); }
    public void setNotifyFriends(boolean notifyFriends) { this.notifyFriends = notifyFriends; }

    /** Whether this user wants push notifications on the given channel ("matches" or "friends"). */
    public boolean wantsNotificationsOn(String channel) {
        return switch (channel) {
            case "matches" -> isNotifyMatches();
            case "friends" -> isNotifyFriends();
            default -> true;
        };
    }

    public Set<Game> getGames() { return games; }
    public void setGames(Set<Game> games) { this.games = games; }
}
