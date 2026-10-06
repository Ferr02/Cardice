package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.Game;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRepository extends JpaRepository<Game, Integer> {
}