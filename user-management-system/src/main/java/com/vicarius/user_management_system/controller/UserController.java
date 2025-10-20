package com.vicarius.user_management_system.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.vicarius.user_management_system.dao.UserDTO;
import com.vicarius.user_management_system.entity.User;
import com.vicarius.user_management_system.service.UserService;

@RestController
@RequestMapping("/v1/users")
public class UserController {
    private final UserService userService;

    @Autowired
    public UserController (UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/createUser")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<String> createUser (@RequestBody UserDTO userDto) {
        try {
            validateUser(userDto);
        }
        catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
        User user = userService.createUser(userDto);
        return ResponseEntity.ok("User created successfully with id: " + user.getId());
    }

    @GetMapping("/all")
    public List<User> getAll () {
        return userService.getAllUsers();
    }

    @GetMapping("/{id}")
    public User getOne (@PathVariable String id) {
        return userService.getUserById(id).orElseThrow( () -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/update")
    public ResponseEntity<String> update (@RequestBody UserDTO input) {
        // validate input not null
        validateForInvalidUserData(input);
        userService.updateUser(input.id(), input.firstName(), input.lastName());
        return ResponseEntity.ok("User updated successfully");
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete (@PathVariable String id) {
        userService.deleteUser(id);
    }

    private void validateUser (UserDTO user) {
        validateForInvalidUserData(user);
        validateUserAlreadyExist(user);
    }

    private void validateUserAlreadyExist (UserDTO user) {
        if(userService.getUserById(user.id()).isPresent()){
            throw new IllegalArgumentException(String.format("User with id %s already exists", user.id()));
        }
    }

    private static void validateForInvalidUserData (UserDTO user) {
        if (user == null || user.firstName() == null || user.firstName().isBlank() || user.lastName() == null
                    || user.lastName().isBlank()) {
            throw new IllegalArgumentException(String.format("Invalid user data: %s", user));
        }
    }
}
