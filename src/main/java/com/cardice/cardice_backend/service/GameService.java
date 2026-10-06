package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.exception.ResourceNotFoundException;
import com.cardice.cardice_backend.model.Game;
import com.cardice.cardice_backend.repository.GameRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GameService {

    private final GameRepository gameRepository;

    public GameService(GameRepository gameRepository) {
        this.gameRepository = gameRepository;
    }

    public List<Game> getGames() {
        return gameRepository.findAll();
    }

    public Game getGameById(Integer id) {
        return gameRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Game not found"));
    }

    public Game createGame(Game game) {
        return gameRepository.save(game);
    }

    public Game updateGame(Integer id, Game game) {
        Game existingGame = gameRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Game not found"));

        existingGame.setName(game.getName());

        return gameRepository.save(existingGame);
    }

    public void deleteGame(Integer id) {
        if (!gameRepository.existsById(id)) {
            throw new ResourceNotFoundException("Game not found");
        }

        gameRepository.deleteById(id);
    }


    
}