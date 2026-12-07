package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.dto.Dtos.BggDetails;
import com.cardice.cardice_backend.dto.Dtos.BggGame;
import com.cardice.cardice_backend.service.BggService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class BggController {

    private final BggService bggService;

    public BggController(BggService bggService) {
        this.bggService = bggService;
    }

    @GetMapping("/bgg/search")
    public List<BggGame> search(@RequestParam(defaultValue = "") String q) {
        return bggService.search(q);
    }

    @GetMapping("/bgg/games/{id}")
    public BggDetails game(@PathVariable Integer id) {
        return bggService.game(id);
    }
}
