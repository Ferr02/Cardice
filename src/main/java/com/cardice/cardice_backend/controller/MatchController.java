package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.dto.Dtos.MatchDto;
import com.cardice.cardice_backend.dto.Dtos.MatchRequest;
import com.cardice.cardice_backend.dto.Dtos.PlayerRequest;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.service.MatchService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    @GetMapping("/matches")
    public List<MatchDto> getMatches(@RequestAttribute("currentUser") User me) {
        return matchService.getMatches(me);
    }

    @PostMapping("/matches")
    public MatchDto createMatch(@RequestAttribute("currentUser") User me,
                                @Valid @RequestBody MatchRequest request) {
        return matchService.createMatch(me, request);
    }

    @GetMapping("/matches/{id}")
    public MatchDto getMatchById(@RequestAttribute("currentUser") User me, @PathVariable Integer id) {
        return matchService.getMatch(me, id);
    }

    @PutMapping("/matches/{id}")
    public MatchDto updateMatch(@RequestAttribute("currentUser") User me, @PathVariable Integer id,
                                @Valid @RequestBody MatchRequest request) {
        return matchService.updateMatch(me, id, request);
    }

    @DeleteMapping("/matches/{id}")
    public void deleteMatch(@RequestAttribute("currentUser") User me, @PathVariable Integer id) {
        matchService.deleteMatch(me, id);
    }

    @PostMapping("/matches/{id}/players")
    public MatchDto addPlayer(@RequestAttribute("currentUser") User me, @PathVariable Integer id,
                              @Valid @RequestBody PlayerRequest request) {
        return matchService.addPlayer(me, id, request);
    }
}
