package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.dto.Dtos.BggDetails;
import com.cardice.cardice_backend.dto.Dtos.BggGame;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.service.BggService;
import com.cardice.cardice_backend.service.CatalogService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class BggController {

    private final BggService bggService;
    private final CatalogService catalogService;

    public BggController(BggService bggService, CatalogService catalogService) {
        this.bggService = bggService;
        this.catalogService = catalogService;
    }

    @GetMapping("/bgg/search")
    public List<BggGame> search(@RequestParam(defaultValue = "") String q) {
        // The imported catalog is ours: no token and no request limit. BoardGameGeek is only the fallback.
        return catalogService.isAvailable() ? catalogService.search(q) : bggService.search(q);
    }

    @GetMapping("/bgg/games/{id}")
    public BggDetails game(@PathVariable Integer id) {
        try {
            return bggService.game(id);
        } catch (ApiException e) {
            // No token or BoardGameGeek is down: show what the catalog knows.
            return catalogService.find(id).map(CatalogService::toDetails).orElseThrow(() -> e);
        }
    }
}
