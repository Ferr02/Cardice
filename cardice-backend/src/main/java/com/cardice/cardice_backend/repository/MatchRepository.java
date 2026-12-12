package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.Match;
import com.cardice.cardice_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MatchRepository extends JpaRepository<Match, Integer> {

    @Query("select distinct m from Match m left join m.players p "
            + "where p.user = :user or m.createdBy = :user "
            + "order by m.playedAt desc, m.id desc")
    List<Match> findVisibleTo(@Param("user") User user);
}
