package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.Guest;
import com.cardice.cardice_backend.model.User;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GuestRepository extends JpaRepository<Guest, Integer> {

    List<Guest> findByOwnerOrderByNameAsc(User owner);

    Optional<Guest> findByIdAndOwner(Integer id, User owner);

    Optional<Guest> findByInviteHash(String inviteHash);

    boolean existsByOwnerAndNameIgnoreCase(User owner, String name);

    long countByOwner(User owner);

    void deleteByOwner(User owner);
}
