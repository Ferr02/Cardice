package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.Friendship;
import com.cardice.cardice_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FriendshipRepository extends JpaRepository<Friendship, Integer> {

    List<Friendship> findByUser(User user);

    boolean existsByUserAndFriend(User user, User friend);

    void deleteByUserAndFriend(User user, User friend);

    void deleteByUser(User user);

    void deleteByFriend(User friend);
}
