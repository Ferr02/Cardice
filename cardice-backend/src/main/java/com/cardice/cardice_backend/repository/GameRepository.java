package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.Game;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GameRepository extends JpaRepository<Game, Integer> {

    Optional<Game> findFirstByNameIgnoreCase(String name);

    Optional<Game> findByBggId(Integer bggId);

    /** BoardGameGeek games only: own games are private to whoever added them. */
    List<Game> findByBggIdIsNotNullOrderByNameAsc();
}
