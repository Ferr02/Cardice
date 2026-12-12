package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.MatchRequest;
import com.cardice.cardice_backend.dto.Dtos.PlayerRequest;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.model.Game;
import com.cardice.cardice_backend.model.Guest;
import com.cardice.cardice_backend.model.Match;
import com.cardice.cardice_backend.model.MatchPlayer;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.AuthTokenRepository;
import com.cardice.cardice_backend.repository.DeviceTokenRepository;
import com.cardice.cardice_backend.repository.FriendshipRepository;
import com.cardice.cardice_backend.repository.GameRepository;
import com.cardice.cardice_backend.repository.GuestClaimRepository;
import com.cardice.cardice_backend.repository.GuestRepository;
import com.cardice.cardice_backend.repository.MatchRepository;
import com.cardice.cardice_backend.repository.PasswordResetCodeRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A deleted account or guest leaves its place in the matches, with the same score and position. */
class DeletedPlayersTest {

    private final UserRepository users = mock(UserRepository.class);
    private final MatchRepository matches = mock(MatchRepository.class);
    private final GuestRepository guests = mock(GuestRepository.class);
    private final FriendService friends = mock(FriendService.class);

    private final UserService userService = new UserService(users, friends, mock(AuthTokenRepository.class),
            mock(DeviceTokenRepository.class), mock(PasswordResetCodeRepository.class),
            mock(FriendshipRepository.class), matches, guests, mock(GuestClaimRepository.class));

    private final GameRepository games = mock(GameRepository.class);
    private final MatchService matchService = new MatchService(matches, games, users, friends,
            mock(PushService.class), guests);

    private final User anna = user(1, "anna");
    private final User biel = user(2, "biel");

    private static User user(int id, String name) {
        User u = new User(id, name, name + "@example.com");
        u.setPassword(new BCryptPasswordEncoder().encode("secret1"));
        return u;
    }

    private static MatchPlayer player(int id, User user, Guest guest, Integer position, Integer score) {
        MatchPlayer p = new MatchPlayer();
        p.setId(id);
        p.setUser(user);
        p.setGuest(guest);
        p.setPosition(position);
        p.setScore(score);
        return p;
    }

    private Match match(User creator, MatchPlayer... players) {
        Match m = new Match(10);
        m.setCreatedBy(creator);
        m.setGame(new Game(5, "Catan"));
        m.setPlayedAt(LocalDate.of(2026, 12, 12));
        for (MatchPlayer p : players) {
            p.setMatch(m);
            m.getPlayers().add(p);
        }
        return m;
    }

    @Test
    void deletingAnAccountKeepsItsPlaceAndThoseOfItsGuests() {
        Guest pau = new Guest("Pau", anna);
        Match m = match(anna, player(1, anna, null, 2, 30), player(2, biel, null, 1, 41), player(3, null, pau, 3, 20));
        when(users.findById(1)).thenReturn(Optional.of(anna));
        when(matches.findVisibleTo(anna)).thenReturn(List.of(m));

        userService.deleteAccount(anna, "secret1");

        assertEquals(3, m.getPlayers().size());
        MatchPlayer annaPlace = m.getPlayers().get(0);
        assertNull(annaPlace.getUser());
        assertTrue(annaPlace.isUserDeleted());
        assertEquals(30, annaPlace.getScore());
        assertEquals(2, annaPlace.getPosition());
        MatchPlayer pauPlace = m.getPlayers().get(2);
        assertNull(pauPlace.getGuest());
        assertTrue(pauPlace.isGuestDeleted());
        assertEquals(20, pauPlace.getScore());
        // Somebody must still be able to edit it: the best placed registered player.
        assertEquals(biel, m.getCreatedBy());
        verify(matches, never()).delete(any());
    }

    @Test
    void aMatchWithNoRegisteredPlayerLeftIsDeleted() {
        Match m = match(anna, player(1, anna, null, 1, null), player(2, null, new Guest("Pau", anna), 2, null));
        when(users.findById(1)).thenReturn(Optional.of(anna));
        when(matches.findVisibleTo(anna)).thenReturn(List.of(m));

        userService.deleteAccount(anna, "secret1");

        verify(matches).delete(m);
    }

    @Test
    void editingAMatchKeepsDeletedPlacesWithTheirKind() {
        MatchPlayer gone = player(7, null, null, 2, 30);
        gone.setUserDeleted(true);
        Match m = match(biel, player(1, biel, null, 1, 41), gone);
        when(users.findById(2)).thenReturn(Optional.of(biel));
        when(matches.findById(10)).thenReturn(Optional.of(m));
        when(games.findById(5)).thenReturn(Optional.of(new Game(5, "Catan")));
        when(friends.friendIds(biel)).thenReturn(Set.of());
        when(matches.save(any())).thenAnswer(call -> call.getArgument(0));

        matchService.updateMatch(biel, 10, new MatchRequest(5, null, List.of(
                new PlayerRequest(2, null, null, 20, 2),
                new PlayerRequest(null, null, 7, 45, 1))));

        MatchPlayer kept = m.getPlayers().get(1);
        assertTrue(kept.isUserDeleted());
        assertEquals(45, kept.getScore());
        assertEquals(1, kept.getPosition());
    }

    @Test
    void aDeletedPlaceCannotBeInvented() {
        Match m = match(biel, player(1, biel, null, 1, 41));
        when(users.findById(2)).thenReturn(Optional.of(biel));
        when(matches.findById(10)).thenReturn(Optional.of(m));
        when(games.findById(5)).thenReturn(Optional.of(new Game(5, "Catan")));
        when(friends.friendIds(biel)).thenReturn(Set.of());

        assertThrows(ApiException.class, () -> matchService.updateMatch(biel, 10, new MatchRequest(5, null, List.of(
                new PlayerRequest(2, null, null, 20, 1),
                new PlayerRequest(null, null, 99, 10, 2)))));
    }
}
