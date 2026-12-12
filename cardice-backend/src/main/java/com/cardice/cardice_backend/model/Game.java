package com.cardice.cardice_backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Game {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String name;

    /** Identificador a BoardGameGeek. Nul si és un joc propi. */
    @Column(unique = true)
    private Integer bggId;

    /** Dades copiades de BoardGameGeek per a mostrar la col·lecció sense tornar-les a demanar. */
    @Column(length = 500)
    private String thumbnail;

    @Column(length = 200)
    private String author;

    private Integer publishYear;

    public Game() {
    }

    public Game(Integer id, String name) {
        this.id = id;
        this.name = name;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getBggId() { return bggId; }
    public void setBggId(Integer bggId) { this.bggId = bggId; }

    public String getThumbnail() { return thumbnail; }
    public void setThumbnail(String thumbnail) { this.thumbnail = thumbnail; }

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }

    public Integer getPublishYear() { return publishYear; }
    public void setPublishYear(Integer publishYear) { this.publishYear = publishYear; }
}
