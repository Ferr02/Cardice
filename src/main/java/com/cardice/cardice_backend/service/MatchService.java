package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.model.Match;
import com.cardice.cardice_backend.repository.MatchRepository;
import com.cardice.cardice_backend.exception.ResourceNotFoundException;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MatchService {

    private final MatchRepository matchRepository;

    public MatchService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    public List<Match> getMatches() {
        return matchRepository.findAll();
    }

    public Match createMatch(Match match) {
        return matchRepository.save(match);
    }

    public Match getMatchById(Integer id) {
        return matchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));
    }

    public void deleteMatch(Integer id) {
        if (!matchRepository.existsById(id)) {
            throw new ResourceNotFoundException("Match not found");
        }

        matchRepository.deleteById(id);
    }
}