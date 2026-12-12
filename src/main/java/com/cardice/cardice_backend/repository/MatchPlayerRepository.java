package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.Guest;
import com.cardice.cardice_backend.model.MatchPlayer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MatchPlayerRepository extends JpaRepository<MatchPlayer, Integer> {

    /** The guest is going away: its places in matches stay, marked as a deleted guest. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update MatchPlayer p set p.guest = null, p.guestDeleted = true where p.guest = :guest")
    int markGuestDeleted(@Param("guest") Guest guest);

    List<MatchPlayer> findByGuest(Guest guest);

}