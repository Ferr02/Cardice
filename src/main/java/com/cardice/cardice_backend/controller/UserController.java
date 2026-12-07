package com.cardice.cardice_backend.controller;

import com.cardice.cardice_backend.dto.Dtos.UserDto;
import com.cardice.cardice_backend.dto.Dtos.UserSearchDto;
import com.cardice.cardice_backend.model.User;
import com.cardice.cardice_backend.service.UserService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/users/search")
    public List<UserSearchDto> search(@RequestAttribute("currentUser") User me,
                                      @RequestParam(defaultValue = "") String q) {
        return userService.search(me, q);
    }

    @GetMapping("/users/{id}")
    public UserDto getUserById(@PathVariable Integer id) {
        return userService.getUser(id);
    }
}
