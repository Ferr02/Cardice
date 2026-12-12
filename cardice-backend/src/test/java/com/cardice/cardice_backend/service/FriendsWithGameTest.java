package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.UserDto;
import com.cardice.cardice_backend.model.Friendship;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.FriendshipRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The game sheet shows which friends have the game, and only friends. */
class FriendsWithGameTest {

    private final FriendshipRepository friendships = mock(FriendshipRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final FriendService service = new FriendService(friendships, users, mock(PushService.class));

    private final User anna = new User(1, "anna", "anna@example.com");
    private final User biel = new User(2, "Biel", "biel@example.com");
    private final User carla = new User(3, "carla", "carla@example.com");

    @Test
    void withoutFriendsNobodyIsLookedUp() {
        when(friendships.findByUser(anna)).thenReturn(List.of());

        assertTrue(service.withGame(anna, 13).isEmpty());
        verify(users, never()).findDistinctByIdInAndGames_BggId(any(), anyInt());
    }

    @Test
    void onlyFriendsAreAskedAndTheyComeSortedByName() {
        when(friendships.findByUser(anna)).thenReturn(List.of(new Friendship(anna, carla), new Friendship(anna, biel)));
        when(users.findDistinctByIdInAndGames_BggId(Set.of(2, 3), 13)).thenReturn(List.of(carla, biel));

        List<UserDto> owners = service.withGame(anna, 13);

        assertEquals(List.of("Biel", "carla"), owners.stream().map(UserDto::username).toList());
    }
}
