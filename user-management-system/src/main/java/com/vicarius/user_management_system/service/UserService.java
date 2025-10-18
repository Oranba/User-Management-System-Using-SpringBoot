package com.vicarius.user_management_system.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.vicarius.user_management_system.dao.UserDTO;
import com.vicarius.user_management_system.entity.User;
import com.vicarius.user_management_system.mapper.UserDTOMapper;
import com.vicarius.user_management_system.repository.UserRepository;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class UserService {
    private final UserRepository userRepository;
    private final UserDTOMapper userDTOMapper = UserDTOMapper.INSTANCE;

    @Autowired
    public UserService (UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Cacheable(value = "users", key = "#userDto.id", unless = "#result == null")
    public User createUser (UserDTO userDto) {
        log.info("Creating new user {}", userDto);
        User user = userDTOMapper.mapToUser(userDto);
        return userRepository.save(user);
    }

    @Cacheable(value = "users", key = "#id", unless = "#result == null || #result.isEmpty()")
    public Optional<User> getUserById (String id) {
        log.info("Fetching user with id {}", id);
        return userRepository.findById(id);
    }

    public List<User> getAllUsers () {
        log.info("Fetching all users");
        return userRepository.findAll();
    }

    @CachePut(value = "users", key = "#user.id", unless = "#result == null")
    public User updateUser (User currentUser, UserDTO updatedUserDto) {
        log.info("Updating user {} with data {}", currentUser.getId(), updatedUserDto);
        User updatedUser = UserDTOMapper.INSTANCE.mapToUser(updatedUserDto);
        return userRepository.save(updatedUser);
    }

    @CacheEvict(value = "users", key = "#id")
    public void deleteUser (String id) {
        log.info("Handling delete request of user with id {}", id);
        if (!userRepository.existsById(id)) {
            log.error("User with id {} not found", id);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        log.info("User with id {} found. Proceeding to delete.", id);
        userRepository.deleteById(id);
    }

    public boolean isUserExists (String id) {
        return userRepository.existsById(id);
    }
}
