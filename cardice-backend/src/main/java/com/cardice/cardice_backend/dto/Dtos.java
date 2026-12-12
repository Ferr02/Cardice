package com.cardice.cardice_backend.dto;

import com.cardice.cardice_backend.model.Game;
import com.cardice.cardice_backend.model.Guest;
import com.cardice.cardice_backend.model.User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** Tots els objectes d'entrada/sortida de l'API (mai s'exposen les entitats directament). */
public final class Dtos {

    private Dtos() {
    }

    private static final String USERNAME_RULE = "^[A-Za-z0-9_.-]+$";
    private static final String USERNAME_MSG =
            "Username must be 3 to 30 characters (letters, numbers, dot, hyphen and underscore)";

    // ---------- Entrada ----------

    public record RegisterRequest(
            @NotBlank(message = "Username is required")
            @Size(min = 3, max = 30, message = USERNAME_MSG)
            @Pattern(regexp = USERNAME_RULE, message = USERNAME_MSG) String username,
            @NotBlank(message = "Email is required")
            @Email(message = "Email is not valid")
            @Size(max = 120, message = "Email is too long") String email,
            @NotBlank(message = "Password is required")
            @Size(min = 6, max = 72, message = "Password must be between 6 and 72 characters") String password,
            @Size(max = 500, message = "Description can be at most 500 characters") String description) {
    }

    public record LoginRequest(
            @NotBlank(message = "Enter your username or email") String identifier,
            @NotBlank(message = "Enter your password") String password) {
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Enter your email") String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "Enter your email") String email,
            @NotBlank(message = "Enter the code") String code,
            @NotBlank(message = "Password is required")
            @Size(min = 6, max = 72, message = "Password must be between 6 and 72 characters") String password) {
    }

    public record DeviceTokenRequest(
            @NotBlank(message = "Device token is missing")
            @Size(max = 500, message = "Invalid device token") String token) {
    }

    public record ProfileRequest(
            @NotBlank(message = "Username is required")
            @Size(min = 3, max = 30, message = USERNAME_MSG)
            @Pattern(regexp = USERNAME_RULE, message = USERNAME_MSG) String username,
            @NotBlank(message = "Email is required")
            @Email(message = "Email is not valid")
            @Size(max = 120, message = "Email is too long") String email,
            @Size(max = 500, message = "Description can be at most 500 characters") String description,
            /** Only needed when the email changes. */
            @Size(max = 72, message = "Password is too long") String currentPassword) {
    }

    public record NotificationSettingsRequest(
            @NotNull(message = "Missing notification setting") Boolean matches,
            @NotNull(message = "Missing notification setting") Boolean friends) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Enter your current password") String currentPassword,
            @NotBlank(message = "Password is required")
            @Size(min = 6, max = 72, message = "Password must be between 6 and 72 characters") String newPassword) {
    }

    public record DeleteAccountRequest(
            @NotBlank(message = "Enter your password") String password) {
    }

    public record GameRequest(
            @NotBlank(message = "Game name is required")
            @Size(max = 100, message = "Game name is too long") String name,
            @Min(value = 1, message = "Invalid BGG id") Integer bggId) {
    }

    public record BggResult(Integer id, String name, Integer year) {
    }

    /** Resultat de cerca amb el que es veu a la llista. */
    public record BggGame(Integer id, String name, Integer year, String thumbnail, List<String> authors) {
    }

    /** Fitxa completa d'un joc de BoardGameGeek. */
    public record BggDetails(Integer id, String name, Integer year, String thumbnail, String image,
                             List<String> authors, String description, Integer minPlayers, Integer maxPlayers,
                             Integer playingTime, Integer minAge, Double rating, Double weight,
                             List<String> categories, List<String> mechanics, List<String> publishers) {
    }

    /** Each player is either a user (userId) or one of the creator's guests (guestId). */
    public record PlayerRequest(
            Integer userId,
            Integer guestId,
            /**
             * Keeps a place whose guest or account was deleted: the id of that match player. Only when editing
             * a match that has one.
             */
            Integer keptPlayerId,
            @Min(value = -1000000, message = "Invalid score")
            @Max(value = 1000000, message = "Invalid score") Integer score,
            @Min(value = 1, message = "Invalid position")
            @Max(value = 100, message = "Invalid position") Integer position) {
    }

    public record MatchRequest(
            @NotNull(message = "Pick a game") Integer gameId,
            LocalDate playedAt,
            @NotEmpty(message = "Add at least one player")
            @Size(max = 20, message = "At most 20 players")
            @Valid List<PlayerRequest> players) {
    }

    // ---------- Sortida ----------

    public record UserDto(Integer id, String username, String description) {
        public static UserDto from(User u) {
            return new UserDto(u.getId(), u.getUsername(), u.getDescription());
        }
    }

    public record MeDto(Integer id, String username, String email, String description,
                        boolean notifyMatches, boolean notifyFriends) {
        public static MeDto from(User u) {
            return new MeDto(u.getId(), u.getUsername(), u.getEmail(), u.getDescription(),
                    u.isNotifyMatches(), u.isNotifyFriends());
        }
    }

    public record UserSearchDto(Integer id, String username, String description, boolean friend) {
    }

    public record AuthResponse(String token, MeDto user) {
    }

    public record GuestRequest(
            @NotBlank(message = "Guest name is required")
            @Size(max = 30, message = "Guest name is too long") String name) {
    }

    public record InviteDto(String code, String url, java.time.Instant expiresAt) {
    }

    /** What anyone holding an invitation code can see before signing up. */
    public record InvitePreviewDto(String guestName, String ownerName, long matches) {
    }

    public record ClaimRequest(@NotBlank(message = "Enter the invitation code") @Size(max = 200) String code) {
    }

    public record ClaimDto(Integer id, Integer guestId, String guestName, UserDto claimant,
                           java.time.Instant createdAt) {
    }

    public record GuestDto(Integer id, String name) {
        public static GuestDto from(Guest g) {
            return new GuestDto(g.getId(), g.getName());
        }
    }

    /**
     * A user, a guest, or (both null) a place whose guest (guestDeleted) or account (userDeleted) was deleted
     * afterwards.
     */
    public record PlayerDto(Integer id, UserDto user, GuestDto guest, boolean guestDeleted, boolean userDeleted,
                            Integer score, Integer position) {
    }

    public record MatchDto(Integer id, Game game, LocalDate playedAt, UserDto createdBy, List<PlayerDto> players) {
    }
}
