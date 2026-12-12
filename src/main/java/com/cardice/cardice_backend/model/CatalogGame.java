package com.cardice.cardice_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** Game from the BoardGameGeek ranks CSV. Read-only: it is only filled by the importer. */
@Entity
@Table(name = "catalog_game", indexes = @Index(name = "idx_catalog_game_name", columnList = "name"))
public class CatalogGame {

    @Id
    private Integer bggId;

    @Column(nullable = false)
    private String name;

    private Integer publishedYear;

    /** Position in the BGG overall ranking, or null when the game is not ranked. */
    private Integer ranking;

    private Double rating;

    private Integer usersRated;

    private boolean expansion;

    public CatalogGame() {
    }

    public Integer getBggId() { return bggId; }
    public String getName() { return name; }
    public Integer getPublishedYear() { return publishedYear; }
    public Integer getRanking() { return ranking; }
    public Double getRating() { return rating; }
    public Integer getUsersRated() { return usersRated; }
    public boolean isExpansion() { return expansion; }
}
