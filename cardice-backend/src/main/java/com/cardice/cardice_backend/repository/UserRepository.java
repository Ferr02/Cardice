package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.User;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByUsernameIgnoreCase(String username);

    Optional<User> findByEmailIgnoreCase(String email);

    List<User> findTop20ByUsernameContainingIgnoreCaseOrderByUsernameAsc(String q);

    /** Which of these users have the BoardGameGeek game in their library. */
    List<User> findDistinctByIdInAndGames_BggId(Collection<Integer> ids, Integer bggId);
}
