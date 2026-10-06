package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.Match;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchRepository extends JpaRepository<Match, Integer> {

}