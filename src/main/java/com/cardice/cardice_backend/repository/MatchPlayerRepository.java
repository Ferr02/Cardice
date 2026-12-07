package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.MatchPlayer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchPlayerRepository extends JpaRepository<MatchPlayer, Integer> {

}