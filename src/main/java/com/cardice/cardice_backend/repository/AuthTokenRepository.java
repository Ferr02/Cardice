package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.AuthToken;
import com.cardice.cardice_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AuthTokenRepository extends JpaRepository<AuthToken, Integer> {

    Optional<AuthToken> findByTokenHash(String tokenHash);

    void deleteByTokenHash(String tokenHash);

    void deleteByUser(User user);

    /** Signs out every device except the one with this token. */
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @org.springframework.data.jpa.repository.Query("delete from AuthToken t where t.user = :user and t.tokenHash <> :keep")
    void deleteOthers(@org.springframework.data.repository.query.Param("user") User user,
                      @org.springframework.data.repository.query.Param("keep") String keepHash);
}
