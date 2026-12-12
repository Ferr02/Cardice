package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.dto.Dtos.ChangePasswordRequest;
import com.cardice.cardice_backend.dto.Dtos.DeleteAccountRequest;
import com.cardice.cardice_backend.dto.Dtos.GameRequest;
import com.cardice.cardice_backend.dto.Dtos.GuestDto;
import com.cardice.cardice_backend.dto.Dtos.GuestRequest;
import com.cardice.cardice_backend.dto.Dtos.MeDto;
import com.cardice.cardice_backend.dto.Dtos.NotificationSettingsRequest;
import com.cardice.cardice_backend.dto.Dtos.ProfileRequest;
import com.cardice.cardice_backend.dto.Dtos.UserDto;
import com.cardice.cardice_backend.model.Game;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.service.FriendService;
import com.cardice.cardice_backend.service.GameService;
import com.cardice.cardice_backend.service.GuestService;
import com.cardice.cardice_backend.service.UserService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Tot el que pertany a l'usuari autenticat: perfil, col·lecció de jocs i amics. */
@RestController
public class MeController {

    private final UserService userService;
    private final GameService gameService;
    private final FriendService friendService;
    private final GuestService guestService;

    public MeController(UserService userService, GameService gameService, FriendService friendService,
                        GuestService guestService) {
        this.guestService = guestService;
        this.userService = userService;
        this.gameService = gameService;
        this.friendService = friendService;
    }

    @GetMapping("/me")
    public MeDto me(@RequestAttribute("currentUser") User me) {
        return userService.getMe(me);
    }

    @PutMapping("/me")
    public MeDto updateMe(@RequestAttribute("currentUser") User me, @Valid @RequestBody ProfileRequest request) {
        return userService.updateProfile(me, request);
    }

    @PutMapping("/me/password")
    public void changePassword(@RequestAttribute("currentUser") User me,
                               @org.springframework.web.bind.annotation.RequestHeader(value = "Authorization", required = false) String authorization,
                               @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(me, request, authorization);
    }

    @PutMapping("/me/notifications")
    public MeDto updateNotifications(@RequestAttribute("currentUser") User me,
                                     @Valid @RequestBody NotificationSettingsRequest request) {
        return userService.updateNotifications(me, request);
    }

    @DeleteMapping("/me")
    public void deleteMe(@RequestAttribute("currentUser") User me, @Valid @RequestBody DeleteAccountRequest request) {
        userService.deleteAccount(me, request.password());
    }

    @GetMapping("/me/games")
    public List<Game> games(@RequestAttribute("currentUser") User me) {
        return gameService.getCollection(me);
    }

    @PostMapping("/me/games")
    public Game addGame(@RequestAttribute("currentUser") User me, @Valid @RequestBody GameRequest request) {
        return gameService.addToCollection(me, request.name(), request.bggId());
    }

    @DeleteMapping("/me/games/{id}")
    public void removeGame(@RequestAttribute("currentUser") User me, @PathVariable Integer id) {
        gameService.removeFromCollection(me, id);
    }

    @GetMapping("/me/guests")
    public List<GuestDto> guests(@RequestAttribute("currentUser") User me) {
        return guestService.list(me);
    }

    @PostMapping("/me/guests")
    public GuestDto addGuest(@RequestAttribute("currentUser") User me, @Valid @RequestBody GuestRequest request) {
        return guestService.create(me, request.name());
    }

    @DeleteMapping("/me/guests/{id}")
    public void removeGuest(@RequestAttribute("currentUser") User me, @PathVariable Integer id) {
        guestService.delete(me, id);
    }

    @GetMapping("/me/friends")
    public List<UserDto> friends(@RequestAttribute("currentUser") User me) {
        return friendService.list(me);
    }

    /** Friends who already have this game (by its BoardGameGeek id), for the game sheet. */
    @GetMapping("/me/friends/with-game/{bggId}")
    public List<UserDto> friendsWithGame(@RequestAttribute("currentUser") User me, @PathVariable Integer bggId) {
        return friendService.withGame(me, bggId);
    }

    @PostMapping("/me/friends/{userId}")
    public void addFriend(@RequestAttribute("currentUser") User me, @PathVariable Integer userId) {
        friendService.add(me, userId);
    }

    @DeleteMapping("/me/friends/{userId}")
    public void removeFriend(@RequestAttribute("currentUser") User me, @PathVariable Integer userId) {
        friendService.remove(me, userId);
    }
}
