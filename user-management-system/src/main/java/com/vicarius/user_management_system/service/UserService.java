package com.vicarius.user_management_system.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
    private final QuotaLimitingService quotaLimitingService;

    @Autowired
    public UserService (UserRepository userRepository, QuotaLimitingService quotaLimitingService) {
        this.userRepository = userRepository;
        this.quotaLimitingService = quotaLimitingService;
    }

    @Transactional
    public User createUser (UserDTO userDto) {
        log.info("Creating new user {}", userDto);
        int inserted = userRepository.insertUserDetails(userDto.id(), userDto.firstName(), userDto.lastName());
        if (inserted == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User with id " + userDto.id() + " already exists");
        }
        return UserDTOMapper.INSTANCE.mapToUser(userDto);
    }

    public Optional<User> getUserById (String id) {
        log.info("Fetching user with id {}", id);
        return userRepository.findById(id);
    }

    public List<User> getAllUsers () {
        log.info("Fetching all users");
        return userRepository.findAll();
    }

    @Transactional
    public void updateUser (String id, String firstName, String lastName) {
        int updated = userRepository.updateUserDetails(id, firstName, lastName);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id " + id);
        }
        log.info("Updated user {} with firstName {} and lastName {}", id, firstName, lastName);
    }

    @Transactional
    public void deleteUser (String id) {
        log.info("Handling delete request of user with id {}", id);

        User lockedUser = userRepository.findByIdForUpdate(id).orElseThrow( () -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        log.info("User with id {} found and locked. Deleting related quota tracking data...", id);

        // 2) Bulk delete quota tracking rows for that user
        quotaLimitingService.deleteQuotaTrackingForUser(id);

        log.info("Proceeding to delete locked user with id {}", id);

        // 3) Delete the managed (locked) User entity
        userRepository.delete(lockedUser);
    }

    public boolean isUserExists (String id) {
        return userRepository.findUserById(id).isPresent();
    }
}
