package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.MatchDto;
import com.cardice.cardice_backend.dto.Dtos.MatchRequest;
import com.cardice.cardice_backend.dto.Dtos.PlayerDto;
import com.cardice.cardice_backend.dto.Dtos.PlayerRequest;
import com.cardice.cardice_backend.dto.Dtos.UserDto;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.exception.ResourceNotFoundException;
import com.cardice.cardice_backend.model.Game;
import com.cardice.cardice_backend.model.Match;
import com.cardice.cardice_backend.model.MatchPlayer;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.GameRepository;
import com.cardice.cardice_backend.repository.MatchRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final GameRepository gameRepository;
    private final UserRepository userRepository;
    private final FriendService friendService;

    private final PushService pushService;

    public MatchService(MatchRepository matchRepository, GameRepository gameRepository,
                        UserRepository userRepository, FriendService friendService, PushService pushService) {
        this.pushService = pushService;
        this.matchRepository = matchRepository;
        this.gameRepository = gameRepository;
        this.userRepository = userRepository;
        this.friendService = friendService;
    }

    @Transactional(readOnly = true)
    public List<MatchDto> getMatches(User current) {
        User me = managed(current);
        return matchRepository.findVisibleTo(me).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public MatchDto getMatch(User current, Integer id) {
        return toDto(findVisible(id, managed(current)));
    }

    @Transactional
    public MatchDto createMatch(User current, MatchRequest req) {
        User me = managed(current);
        Match match = new Match();
        match.setCreatedBy(me);
        match.setGame(findGame(req.gameId()));
        match.setPlayedAt(req.playedAt() != null ? req.playedAt() : LocalDate.now());
        applyPlayers(match, req.players(), allowedUsers(me, Set.of()));
        Match saved = matchRepository.save(match);
        notifyAdded(saved, me, saved.getPlayers().stream().map(MatchPlayer::getUser).toList());
        return toDto(saved);
    }

    /** Edita joc, data i resultat. Només ho pot fer qui va crear la partida. */
    @Transactional
    public MatchDto updateMatch(User current, Integer id, MatchRequest req) {
        User me = managed(current);
        Match match = findVisible(id, me);
        requireCreator(match, me);

        Set<Integer> existing = new HashSet<>();
        match.getPlayers().forEach(p -> existing.add(p.getUser().getId()));

        match.setGame(findGame(req.gameId()));
        if (req.playedAt() != null) {
            match.setPlayedAt(req.playedAt());
        }
        applyPlayers(match, req.players(), allowedUsers(me, existing));
        Match saved = matchRepository.save(match);
        notifyAdded(saved, me, saved.getPlayers().stream().map(MatchPlayer::getUser)
                .filter(u -> !existing.contains(u.getId())).toList());
        return toDto(saved);
    }

    @Transactional
    public void deleteMatch(User current, Integer id) {
        User me = managed(current);
        Match match = findVisible(id, me);
        requireCreator(match, me);
        matchRepository.delete(match);
    }

    /** Qualsevol participant pot afegir un dels seus amics a la partida. */
    @Transactional
    public MatchDto addPlayer(User current, Integer id, PlayerRequest req) {
        User me = managed(current);
        Match match = findVisible(id, me);

        if (!allowedUsers(me, Set.of()).contains(req.userId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can only add your friends");
        }
        boolean present = match.getPlayers().stream().anyMatch(p -> p.getUser().getId().equals(req.userId()));
        if (present) {
            throw new ApiException(HttpStatus.CONFLICT, "This player is already in the match");
        }

        MatchPlayer player = newPlayer(match, req);
        match.getPlayers().add(player);
        Match saved = matchRepository.save(match);
        notifyAdded(saved, me, List.of(player.getUser()));
        return toDto(saved);
    }

    // ---------- Ajudes ----------

    /** Avisa els jugadors acabats d'afegir, menys qui ho ha fet. */
    private void notifyAdded(Match match, User author, List<User> added) {
        List<User> others = added.stream().filter(u -> !u.getId().equals(author.getId())).toList();
        pushService.send(others, "New match",
                author.getUsername() + " added you to a match of " + match.getGame().getName(), "matches");
    }

    private User managed(User current) {
        return userRepository.findById(current.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in"));
    }

    private Game findGame(Integer gameId) {
        return gameRepository.findById(gameId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "The game does not exist"));
    }

    private Set<Integer> allowedUsers(User me, Set<Integer> extra) {
        Set<Integer> allowed = new HashSet<>(friendService.friendIds(me));
        allowed.add(me.getId());
        allowed.addAll(extra);
        return allowed;
    }

    private void applyPlayers(Match match, List<PlayerRequest> requests, Set<Integer> allowed) {
        Set<Integer> seen = new HashSet<>();
        List<MatchPlayer> players = new ArrayList<>();
        for (PlayerRequest r : requests) {
            if (!seen.add(r.userId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "A player cannot appear twice");
            }
            if (!allowed.contains(r.userId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "You can only add yourself and your friends");
            }
            players.add(newPlayer(match, r));
        }
        match.getPlayers().clear();
        match.getPlayers().addAll(players);
    }

    private MatchPlayer newPlayer(Match match, PlayerRequest r) {
        User user = userRepository.findById(r.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "The player does not exist"));
        MatchPlayer player = new MatchPlayer();
        player.setMatch(match);
        player.setUser(user);
        player.setScore(r.score());
        player.setPosition(r.position());
        return player;
    }

    private boolean canView(Match match, User me) {
        boolean creator = match.getCreatedBy() != null && match.getCreatedBy().getId().equals(me.getId());
        return creator || match.getPlayers().stream().anyMatch(p -> p.getUser().getId().equals(me.getId()));
    }

    private Match findVisible(Integer id, User me) {
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));
        if (!canView(match, me)) {
            // No revelem que la partida existeix.
            throw new ResourceNotFoundException("Match not found");
        }
        return match;
    }

    private void requireCreator(Match match, User me) {
        if (match.getCreatedBy() == null || !match.getCreatedBy().getId().equals(me.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the creator of the match can do this");
        }
    }

    private MatchDto toDto(Match match) {
        List<PlayerDto> players = match.getPlayers().stream()
                .sorted(Comparator
                        .comparing((MatchPlayer p) -> p.getPosition() == null ? Integer.MAX_VALUE : p.getPosition())
                        .thenComparing(p -> p.getUser().getUsername().toLowerCase()))
                .map(p -> new PlayerDto(p.getId(), UserDto.from(p.getUser()), p.getScore(), p.getPosition()))
                .toList();
        UserDto creator = match.getCreatedBy() == null ? null : UserDto.from(match.getCreatedBy());
        return new MatchDto(match.getId(), match.getGame(), match.getPlayedAt(), creator, players);
    }
}
