package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.model.Game;
import com.cardice.cardice_backend.service.GameService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Catàleg compartit de jocs (només lectura). La col·lecció de cada usuari és a /me/games. */
@RestController
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @GetMapping("/games")
    public List<Game> getGames() {
        return gameService.getCatalog();
    }

    @GetMapping("/games/{id}")
    public Game getGameById(@PathVariable Integer id) {
        return gameService.getGameById(id);
    }
}
