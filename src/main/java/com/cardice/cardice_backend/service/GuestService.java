package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.dto.Dtos.GuestDto;
import com.cardice.cardice_backend.exception.ApiException;
import com.cardice.cardice_backend.exception.ResourceNotFoundException;
import com.cardice.cardice_backend.model.Guest;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.repository.GuestClaimRepository;
import com.cardice.cardice_backend.repository.GuestRepository;
import com.cardice.cardice_backend.repository.MatchPlayerRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class GuestService {

    private static final int MAX_GUESTS = 50;

    private final GuestRepository guestRepository;
    private final MatchPlayerRepository matchPlayerRepository;
    private final GuestClaimRepository claimRepository;

    public GuestService(GuestRepository guestRepository, MatchPlayerRepository matchPlayerRepository,
                        GuestClaimRepository claimRepository) {
        this.claimRepository = claimRepository;
        this.guestRepository = guestRepository;
        this.matchPlayerRepository = matchPlayerRepository;
    }

    @Transactional(readOnly = true)
    public List<GuestDto> list(User me) {
        return guestRepository.findByOwnerOrderByNameAsc(me).stream().map(GuestDto::from).toList();
    }

    @Transactional
    public GuestDto create(User me, String rawName) {
        String name = rawName.trim();
        if (name.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Guest name is required");
        }
        if (guestRepository.existsByOwnerAndNameIgnoreCase(me, name)) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have a guest with this name");
        }
        if (guestRepository.countByOwner(me) >= MAX_GUESTS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can have at most " + MAX_GUESTS + " guests");
        }
        return GuestDto.from(guestRepository.save(new Guest(name, me)));
    }

    /**
     * Deletes the guest. The matches they played keep their score and result, shown as a deleted guest;
     * that can't be undone, and an account can no longer claim them.
     */
    @Transactional
    public void delete(User me, Integer id) {
        Guest guest = guestRepository.findByIdAndOwner(id, me)
                .orElseThrow(() -> new ResourceNotFoundException("Guest not found"));
        claimRepository.deleteByGuest(guest);
        matchPlayerRepository.markGuestDeleted(guest);
        guestRepository.delete(guest);
    }
}
