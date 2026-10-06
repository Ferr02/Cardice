package com.cardice.cardice_backend.repository;

import com.cardice.cardice_backend.model.User;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Integer> {

}