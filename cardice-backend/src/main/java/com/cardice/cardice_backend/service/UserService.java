package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.ChangePasswordRequest;
import com.cardice.cardice_backend.dto.Dtos.MeDto;
import com.cardice.cardice_backend.dto.Dtos.NotificationSettingsRequest;
import com.cardice.cardice_backend.dto.Dtos.ProfileRequest;
import com.cardice.cardice_backend.dto.Dtos.UserDto;
import com.cardice.cardice_backend.dto.Dtos.UserSearchDto;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.exception.ResourceNotFoundException;
import com.cardice.cardice_backend.model.Match;
import com.cardice.cardice_backend.model.MatchPlayer;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.AuthTokenRepository;
import com.cardice.cardice_backend.repository.DeviceTokenRepository;
import com.cardice.cardice_backend.repository.FriendshipRepository;
import com.cardice.cardice_backend.repository.GuestClaimRepository;
import com.cardice.cardice_backend.repository.GuestRepository;
import com.cardice.cardice_backend.repository.MatchRepository;
import com.cardice.cardice_backend.repository.PasswordResetCodeRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class UserService {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    private final UserRepository userRepository;
    private final FriendService friendService;
    private final AuthTokenRepository tokenRepository;
    private final DeviceTokenRepository deviceRepository;
    private final PasswordResetCodeRepository codeRepository;
    private final FriendshipRepository friendshipRepository;
    private final MatchRepository matchRepository;
    private final GuestRepository guestRepository;
    private final GuestClaimRepository claimRepository;

    public UserService(UserRepository userRepository, FriendService friendService,
                       AuthTokenRepository tokenRepository, DeviceTokenRepository deviceRepository,
                       PasswordResetCodeRepository codeRepository, FriendshipRepository friendshipRepository,
                       MatchRepository matchRepository, GuestRepository guestRepository,
                       GuestClaimRepository claimRepository) {
        this.guestRepository = guestRepository;
        this.claimRepository = claimRepository;
        this.userRepository = userRepository;
        this.friendService = friendService;
        this.tokenRepository = tokenRepository;
        this.deviceRepository = deviceRepository;
        this.codeRepository = codeRepository;
        this.friendshipRepository = friendshipRepository;
        this.matchRepository = matchRepository;
    }

    /** Usuari gestionat per JPA a partir de l'usuari autenticat. */
    User managed(User current) {
        return userRepository.findById(current.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in"));
    }

    @Transactional(readOnly = true)
    public MeDto getMe(User current) {
        return MeDto.from(managed(current));
    }

    @Transactional
    public MeDto updateProfile(User current, ProfileRequest req) {
        User me = managed(current);
        String username = req.username().trim();

        userRepository.findByUsernameIgnoreCase(username)
                .filter(other -> !other.getId().equals(me.getId()))
                .ifPresent(other -> {
                    throw new ApiException(HttpStatus.CONFLICT, "This username is already taken");
                });

        String email = req.email().trim();
        if (!email.equalsIgnoreCase(me.getEmail())) {
            // The email is how a lost account is recovered, so changing it needs the password.
            if (req.currentPassword() == null || req.currentPassword().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Enter your current password to change your email");
            }
            requirePassword(me, req.currentPassword());
            userRepository.findByEmailIgnoreCase(email)
                    .filter(other -> !other.getId().equals(me.getId()))
                    .ifPresent(other -> {
                        throw new ApiException(HttpStatus.CONFLICT, "This email is already registered");
                    });
            me.setEmail(email);
        }

        me.setUsername(username);
        me.setDescription(AuthService.clean(req.description()));
        return MeDto.from(userRepository.save(me));
    }

    /** Changes the password and signs out every other device; the one that asked stays signed in. */
    @Transactional
    public void changePassword(User current, ChangePasswordRequest req, String authorization) {
        User me = managed(current);
        requirePassword(me, req.currentPassword());
        if (req.newPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        me.setPassword(encoder.encode(req.newPassword()));
        userRepository.save(me);
        String token = AuthService.extractToken(authorization);
        if (token != null) {
            tokenRepository.deleteOthers(me, AuthService.hash(token));
        } else {
            tokenRepository.deleteByUser(me);
        }
    }

    @Transactional
    public MeDto updateNotifications(User current, NotificationSettingsRequest req) {
        User me = managed(current);
        me.setNotifyMatches(req.matches());
        me.setNotifyFriends(req.friends());
        return MeDto.from(userRepository.save(me));
    }

    /**
     * Deletes the account and everything that hangs from it. Matches stay for the other players with the
     * same results: the user's place (and those of their guests) is kept as a deleted player. A match the
     * user created passes to the best placed registered player left, and one with nobody left is deleted.
     */
    @Transactional
    public void deleteAccount(User current, String password) {
        User me = managed(current);
        requirePassword(me, password);

        tokenRepository.deleteByUser(me);
        deviceRepository.deleteByUser(me);
        codeRepository.findByUser(me).ifPresent(codeRepository::delete);
        claimRepository.deleteInvolving(me);
        friendshipRepository.deleteByUser(me);
        friendshipRepository.deleteByFriend(me);
        me.getGames().clear();

        for (Match match : matchRepository.findVisibleTo(me)) {
            // The user's place and those of their guests stay, with their score and position.
            for (MatchPlayer p : match.getPlayers()) {
                if (p.getUser() != null && p.getUser().getId().equals(me.getId())) {
                    p.setUser(null);
                    p.setUserDeleted(true);
                } else if (p.getGuest() != null && p.getGuest().getOwner().getId().equals(me.getId())) {
                    p.setGuest(null);
                    p.setGuestDeleted(true);
                }
            }
            Optional<User> heir = match.getPlayers().stream()
                    .filter(p -> p.getUser() != null)
                    .min(Comparator.comparing((MatchPlayer p) ->
                            p.getPosition() == null ? Integer.MAX_VALUE : p.getPosition()))
                    .map(MatchPlayer::getUser);
            // A match with no registered user left is visible to nobody: drop it.
            if (heir.isEmpty()) {
                matchRepository.delete(match);
            } else {
                // Somebody must still be able to edit it.
                if (match.getCreatedBy() == null || match.getCreatedBy().getId().equals(me.getId())) {
                    match.setCreatedBy(heir.get());
                }
                matchRepository.save(match);
            }
        }
        // Everything that points at the user must be gone before the user itself is.
        matchRepository.flush();
        // A guest can only be in matches its owner created, so the loop above already freed all of them.
        guestRepository.deleteByOwner(me);
        userRepository.flush();

        userRepository.delete(me);
    }

    private void requirePassword(User me, String password) {
        if (password == null || me.getPassword() == null || !encoder.matches(password, me.getPassword())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Incorrect password");
        }
    }

    @Transactional(readOnly = true)
    public List<UserSearchDto> search(User current, String query) {
        String q = query == null ? "" : query.trim();
        if (q.length() < 2) {
            return List.of();
        }
        User me = managed(current);
        Set<Integer> friendIds = friendService.friendIds(me);
        return userRepository.findTop20ByUsernameContainingIgnoreCaseOrderByUsernameAsc(q).stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .map(u -> new UserSearchDto(u.getId(), u.getUsername(), u.getDescription(),
                        friendIds.contains(u.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public UserDto getUser(Integer id) {
        return userRepository.findById(id)
                .map(UserDto::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
