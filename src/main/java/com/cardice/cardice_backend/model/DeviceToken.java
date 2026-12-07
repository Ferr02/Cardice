package com.cardice.cardice_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/**
 * Un mòbil que pot rebre notificacions push d'un usuari. Un usuari pot tindre'n diversos, i cada token és d'un
 * sol usuari alhora (si un altre entra en el mateix mòbil, el token passa a ser seu).
 */
@Entity
public class DeviceToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private User user;

    @Column(unique = true, nullable = false, length = 500)
    private String token;

    public DeviceToken() {
    }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
}
