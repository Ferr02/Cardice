package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.Guest;
import com.cardice.cardice_backend.model.GuestClaim;
import com.cardice.cardice_backend.model.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GuestClaimRepository extends JpaRepository<GuestClaim, Integer> {

    Optional<GuestClaim> findByGuestAndClaimant(Guest guest, User claimant);

    @Query("select c from GuestClaim c where c.guest.owner = :owner order by c.createdAt desc")
    List<GuestClaim> findForOwner(@Param("owner") User owner);

    /** Clears the context: claims already loaded would still point at a guest that is about to be deleted. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from GuestClaim c where c.guest = :guest")
    void deleteByGuest(@Param("guest") Guest guest);

    @Modifying(flushAutomatically = true)
    @Query("delete from GuestClaim c where c.claimant = :user "
            + "or c.guest in (select g from Guest g where g.owner = :user)")
    void deleteInvolving(@Param("user") User user);
}
