package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.UserDto;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.exception.ResourceNotFoundException;
import com.cardice.cardice_backend.model.Friendship;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.FriendshipRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class FriendService {

    private final FriendshipRepository friendshipRepository;
    private final UserRepository userRepository;

    private final PushService pushService;

    public FriendService(FriendshipRepository friendshipRepository, UserRepository userRepository,
                         PushService pushService) {
        this.pushService = pushService;
        this.friendshipRepository = friendshipRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Set<Integer> friendIds(User me) {
        return friendshipRepository.findByUser(me).stream()
                .map(f -> f.getFriend().getId())
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public List<UserDto> list(User current) {
        return friendshipRepository.findByUser(current).stream()
                .map(f -> UserDto.from(f.getFriend()))
                .sorted(Comparator.comparing(u -> u.username().toLowerCase()))
                .toList();
    }

    /** Friends who have this BoardGameGeek game in their library. Nobody else's library is revealed. */
    @Transactional(readOnly = true)
    public List<UserDto> withGame(User current, Integer bggId) {
        Set<Integer> ids = friendIds(current);
        if (ids.isEmpty()) {
            return List.of();
        }
        return userRepository.findDistinctByIdInAndGames_BggId(ids, bggId).stream()
                .map(UserDto::from)
                .sorted(Comparator.comparing(u -> u.username().toLowerCase()))
                .toList();
    }

    @Transactional
    public void add(User current, Integer friendId) {
        if (current.getId().equals(friendId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot add yourself");
        }
        User friend = userRepository.findById(friendId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (friendshipRepository.existsByUserAndFriend(current, friend)) {
            return;
        }
        friendshipRepository.save(new Friendship(current, friend));
        if (!friendshipRepository.existsByUserAndFriend(friend, current)) {
            friendshipRepository.save(new Friendship(friend, current));
        }
        pushService.send(List.of(friend), "New friend",
                current.getUsername() + " added you as a friend", "friends");
    }

    @Transactional
    public void remove(User current, Integer friendId) {
        User friend = userRepository.findById(friendId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        friendshipRepository.deleteByUserAndFriend(current, friend);
        friendshipRepository.deleteByUserAndFriend(friend, current);
    }
}
