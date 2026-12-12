package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.BggDetails;
import com.cardice.cardice_backend.dto.Dtos.BggResult;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.exception.ResourceNotFoundException;
import com.cardice.cardice_backend.model.Game;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.GameRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Els jocs formen un catàleg compartit (per nom) i cada usuari té la seua col·lecció.
 * Eliminar un joc de la col·lecció no l'esborra del catàleg ni de les partides ja jugades.
 */
@Service
public class GameService {

    private final GameRepository gameRepository;
    private final UserRepository userRepository;
    private final BggService bggService;
    private final CatalogService catalogService;

    public GameService(GameRepository gameRepository, UserRepository userRepository, BggService bggService,
                       CatalogService catalogService) {
        this.catalogService = catalogService;
        this.gameRepository = gameRepository;
        this.userRepository = userRepository;
        this.bggService = bggService;
    }

    /**
     * Catàleg per als suggeriments: només jocs de BoardGameGeek. Els jocs propis no hi surten, perquè
     * revelarien als altres usuaris el que algú ha escrit a la seua biblioteca.
     */
    public List<Game> getCatalog() {
        return gameRepository.findByBggIdIsNotNullOrderByNameAsc();
    }

    /** Only BoardGameGeek games, like the catalog: an own game is not shown to anybody else. */
    public Game getGameById(Integer id) {
        return gameRepository.findById(id)
                .filter(g -> g.getBggId() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Game not found"));
    }

    @Transactional
    public List<Game> getCollection(User current) {
        User me = managed(current);
        completeFromBgg(me.getGames().stream().toList());
        return me.getGames().stream()
                .sorted(Comparator.comparing(g -> g.getName().toLowerCase()))
                .toList();
    }

    /** Afegeix un joc de BoardGameGeek (bggId) o un joc propi (bggId nul, només nom). */
    @Transactional
    public Game addToCollection(User current, String rawName, Integer bggId) {
        User me = managed(current);
        Game game = bggId != null ? findOrCreateBggGame(bggId) : findOrCreateOwnGame(rawName);

        boolean already = me.getGames().stream().anyMatch(g -> g.getId().equals(game.getId()));
        if (already) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have this game");
        }
        me.getGames().add(game);
        userRepository.save(me);
        return game;
    }

    @Transactional
    public void removeFromCollection(User current, Integer gameId) {
        User me = managed(current);
        boolean removed = me.getGames().removeIf(g -> g.getId().equals(gameId));
        if (!removed) {
            throw new ResourceNotFoundException("Game not found in your library");
        }
        userRepository.save(me);
    }

    private Game findOrCreateOwnGame(String rawName) {
        String name = rawName.trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Game name is required");
        }
        return gameRepository.findFirstByNameIgnoreCase(name)
                .orElseGet(() -> gameRepository.save(new Game(null, name)));
    }

    private Game findOrCreateBggGame(Integer bggId) {
        return gameRepository.findByBggId(bggId).orElseGet(() -> {
            BggResult known = bggService.findKnown(bggId)
                    .or(() -> catalogService.find(bggId)
                            .map(c -> new BggResult(c.getBggId(), c.getName(), c.getPublishedYear())))
                    .orElseThrow(() -> new ApiException(
                    HttpStatus.BAD_REQUEST, "The game could not be verified. Please search for it again."));
            // Si ja existia un joc propi amb aquest nom, l'enllacem amb BGG en lloc de duplicar-lo.
            Game game = gameRepository.findFirstByNameIgnoreCase(known.name())
                    .filter(g -> g.getBggId() == null)
                    .orElseGet(() -> new Game(null, known.name()));
            game.setBggId(bggId);
            if (game.getPublishYear() == null) {
                game.setPublishYear(known.year());
            }
            return gameRepository.save(game);
        });
    }

    /**
     * Ompli foto, autor i any dels jocs de BGG que encara no els tenen. Si BGG no respon (o no hi ha token),
     * la col·lecció es mostra igual i es tornarà a intentar la pròxima vegada.
     */
    private void completeFromBgg(List<Game> games) {
        List<Game> pending = games.stream()
                .filter(g -> g.getBggId() != null && g.getThumbnail() == null)
                .toList();
        if (pending.isEmpty()) {
            return;
        }
        try {
            Map<Integer, BggDetails> details = bggService.details(pending.stream().map(Game::getBggId).toList());
            pending.forEach(game -> {
                BggDetails d = details.get(game.getBggId());
                if (d == null) {
                    return;
                }
                // Cadena buida: BGG no té foto i no cal tornar-la a demanar.
                game.setThumbnail(d.thumbnail() == null || d.thumbnail().length() > 500 ? "" : d.thumbnail());
                String authors = String.join(", ", d.authors());
                game.setAuthor(authors.length() > 200 ? authors.substring(0, 200) : authors);
                game.setPublishYear(d.year());
                gameRepository.save(game);
            });
        } catch (ApiException e) {
            // Sense dades de BGG per ara.
        }
    }

    private User managed(User current) {
        return userRepository.findById(current.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in"));
    }
}
