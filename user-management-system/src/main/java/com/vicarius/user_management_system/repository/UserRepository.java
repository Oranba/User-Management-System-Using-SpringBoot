package com.vicarius.user_management_system.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.vicarius.user_management_system.entity.User;

import jakarta.persistence.LockModeType;

@Repository
public interface UserRepository extends JpaRepository<User, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate (@Param("id") String id);

    @Query("select u from User u where u.id = :id")
    Optional<User> findUserById (@Param("id") String id);

    // create update method to update user details in database while considering concurrency issues. Use
    // JPQL and PESSIMISTIC_WRITE lock
    @Modifying
    @Query("update User u set u.firstName = :firstName, u.lastName = :lastName where u.id = :id")
    int updateUserDetails (@Param("id") String id, @Param("firstName") String firstName, @Param("lastName") String lastName);

    // create insert into method to insert user details in database while considering concurrency
    // issues. Use JPQL and PESSIMISTIC_WRITE lock
    @Modifying
    @Query(value = "INSERT INTO users (id, first_name, last_name) VALUES (:id, :firstName, :lastName)", nativeQuery = true)
    int insertUserDetails (@Param("id") String id, @Param("firstName") String firstName, @Param("lastName") String lastName);

}
