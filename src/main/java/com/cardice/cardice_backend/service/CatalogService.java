package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.BggDetails;
import com.cardice.cardice_backend.dto.Dtos.BggGame;
import com.cardice.cardice_backend.model.CatalogGame;
import com.cardice.cardice_backend.repository.CatalogGameRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Game search over the catalog imported from the BoardGameGeek CSV. It lives in our own database, so it
 * needs no token and has no request limit. Data from BoardGameGeek: credit the source.
 */
@Service
public class CatalogService {

    private static final int MAX_RESULTS = 20;

    private final CatalogGameRepository repository;

    public CatalogService(CatalogGameRepository repository) {
        this.repository = repository;
    }

    /** True once the CSV has been imported. */
    public boolean isAvailable() {
        return repository.count() > 0;
    }

    public List<BggGame> search(String raw) {
        String query = raw == null ? "" : raw.trim();
        if (query.length() < 2) {
            return List.of();
        }
        if (query.length() > 100) {
            query = query.substring(0, 100);
        }
        String escaped = query.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return repository.search("%" + escaped + "%", escaped + "%", PageRequest.of(0, MAX_RESULTS)).stream()
                .map(c -> new BggGame(c.getBggId(), c.getName(), c.getPublishedYear(), null, List.of()))
                .toList();
    }

    public Optional<CatalogGame> find(Integer bggId) {
        return repository.findById(bggId);
    }

    /** What we know about a game without asking BoardGameGeek: name, year and rating. */
    public static BggDetails toDetails(CatalogGame c) {
        return new BggDetails(c.getBggId(), c.getName(), c.getPublishedYear(), null, null, List.of(), null,
                null, null, null, null, c.getRating(), null, List.of(), List.of(), List.of());
    }
}
