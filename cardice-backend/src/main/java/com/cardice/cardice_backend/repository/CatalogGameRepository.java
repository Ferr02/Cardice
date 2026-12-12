package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.CatalogGame;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CatalogGameRepository extends JpaRepository<CatalogGame, Integer> {

    /** Names that start with the text come first, then the most rated ones. '!' is the LIKE escape character. */
    @Query("select c from CatalogGame c where c.expansion = false and c.name like :contains escape '!' "
            + "order by case when c.name like :prefix escape '!' then 0 else 1 end, c.usersRated desc, c.name")
    List<CatalogGame> search(@Param("contains") String contains, @Param("prefix") String prefix, Pageable page);
}
