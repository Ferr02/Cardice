package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.ClaimDto;
import com.cardice.cardice_backend.dto.Dtos.InviteDto;
import com.cardice.cardice_backend.dto.Dtos.InvitePreviewDto;
import com.cardice.cardice_backend.dto.Dtos.UserDto;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.exception.ResourceNotFoundException;
import com.cardice.cardice_backend.model.Guest;
import com.cardice.cardice_backend.model.GuestClaim;
import com.cardice.cardice_backend.model.Match;
import com.cardice.cardice_backend.model.MatchPlayer;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.GuestClaimRepository;
import com.cardice.cardice_backend.repository.GuestRepository;
import com.cardice.cardice_backend.repository.MatchPlayerRepository;
import com.cardice.cardice_backend.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * Handing a guest over to a real account. The owner shares a link; whoever opens it signs up (or signs in)
 * and asks to claim the guest; the owner accepts, and then the guest's matches move to that account.
 */
@Service
public class GuestClaimService {

    private static final Duration INVITE_TTL = Duration.ofDays(7);
    private static final String INVALID_INVITE = "This invitation is invalid or has expired";

    private final SecureRandom random = new SecureRandom();

    private final GuestRepository guestRepository;
    private final GuestClaimRepository claimRepository;
    private final MatchPlayerRepository matchPlayerRepository;
    private final UserRepository userRepository;
    private final FriendService friendService;
    private final PushService pushService;
    private final String publicUrl;

    public GuestClaimService(GuestRepository guestRepository, GuestClaimRepository claimRepository,
                             MatchPlayerRepository matchPlayerRepository, UserRepository userRepository,
                             FriendService friendService, PushService pushService,
                             @Value("${app.public-url:http://localhost:8080}") String publicUrl) {
        this.guestRepository = guestRepository;
        this.claimRepository = claimRepository;
        this.matchPlayerRepository = matchPlayerRepository;
        this.userRepository = userRepository;
        this.friendService = friendService;
        this.pushService = pushService;
        this.publicUrl = publicUrl.endsWith("/") ? publicUrl.substring(0, publicUrl.length() - 1) : publicUrl;
    }

    /** New invitation for a guest. The previous one stops working. */
    @Transactional
    public InviteDto invite(User me, Integer guestId) {
        Guest guest = guestRepository.findByIdAndOwner(guestId, me)
                .orElseThrow(() -> new ResourceNotFoundException("Guest not found"));
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expires = Instant.now().plus(INVITE_TTL);
        guest.setInvite(hash(code), expires);
        guestRepository.save(guest);
        return new InviteDto(code, publicUrl + "/claim/" + code, expires);
    }

    /** Public: lets the invited person see what they are about to claim. */
    @Transactional(readOnly = true)
    public InvitePreviewDto preview(String code) {
        Guest guest = validGuest(code);
        long matches = matchPlayerRepository.findByGuest(guest).size();
        return new InvitePreviewDto(guest.getName(), guest.getOwner().getUsername(), matches);
    }

    /** The invited user asks to claim the guest. The owner has to accept. */
    @Transactional
    public ClaimDto request(User me, String code) {
        Guest guest = validGuest(code.trim());
        User claimant = userRepository.findById(me.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in"));
        if (guest.getOwner().getId().equals(claimant.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot claim your own guest");
        }
        GuestClaim claim = claimRepository.findByGuestAndClaimant(guest, claimant).orElse(null);
        if (claim == null) {
            claim = claimRepository.save(new GuestClaim(guest, claimant));
            pushService.send(List.of(guest.getOwner()), "Guest claim",
                    claimant.getUsername() + " wants to claim your guest " + guest.getName(), "friends");
        }
        return toDto(claim);
    }

    @Transactional(readOnly = true)
    public List<ClaimDto> incoming(User me) {
        return claimRepository.findForOwner(me).stream().map(this::toDto).toList();
    }

    /**
     * The owner accepts: the guest's matches go to the claimant, they become friends and the guest disappears.
     * In a match where the claimant already played, their own place is kept and the guest's is dropped.
     */
    @Transactional
    public void accept(User me, Integer claimId) {
        GuestClaim claim = ownedClaim(me, claimId);
        Guest guest = claim.getGuest();
        User claimant = claim.getClaimant();

        for (MatchPlayer player : matchPlayerRepository.findByGuest(guest)) {
            Match match = player.getMatch();
            boolean alreadyIn = match.getPlayers().stream()
                    .anyMatch(p -> p.getUser() != null && p.getUser().getId().equals(claimant.getId()));
            if (alreadyIn) {
                match.getPlayers().remove(player);
            } else {
                player.setUser(claimant);
                player.setGuest(null);
            }
        }
        matchPlayerRepository.flush();

        friendService.add(guestOwner(guest), claimant.getId());
        claimRepository.deleteByGuest(guest);
        guestRepository.delete(guest);
        pushService.send(List.of(claimant), "Guest claimed",
                guest.getOwner().getUsername() + " accepted: the matches of " + guest.getName() + " are now yours",
                "matches");
    }

    @Transactional
    public void reject(User me, Integer claimId) {
        claimRepository.delete(ownedClaim(me, claimId));
    }

    private User guestOwner(Guest guest) {
        return userRepository.findById(guest.getOwner().getId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in"));
    }

    private GuestClaim ownedClaim(User me, Integer claimId) {
        GuestClaim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Claim not found"));
        if (!claim.getGuest().getOwner().getId().equals(me.getId())) {
            // Don't reveal that it exists.
            throw new ResourceNotFoundException("Claim not found");
        }
        return claim;
    }

    private Guest validGuest(String code) {
        Guest guest = guestRepository.findByInviteHash(hash(code))
                .orElseThrow(() -> new ResourceNotFoundException(INVALID_INVITE));
        if (guest.getInviteExpiresAt() == null || guest.getInviteExpiresAt().isBefore(Instant.now())) {
            throw new ResourceNotFoundException(INVALID_INVITE);
        }
        return guest;
    }

    private ClaimDto toDto(GuestClaim c) {
        return new ClaimDto(c.getId(), c.getGuest().getId(), c.getGuest().getName(),
                UserDto.from(c.getClaimant()), c.getCreatedAt());
    }

    private static String hash(String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
