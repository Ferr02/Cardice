package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.DeviceToken;
import com.cardice.cardice_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Integer> {

    Optional<DeviceToken> findByToken(String token);

    List<DeviceToken> findByUserIn(Collection<User> users);

    @Transactional
    void deleteByToken(String token);

    @Transactional
    void deleteByUser(User user);
}
