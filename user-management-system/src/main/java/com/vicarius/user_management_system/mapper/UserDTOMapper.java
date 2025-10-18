package com.vicarius.user_management_system.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import com.vicarius.user_management_system.dao.UserDTO;
import com.vicarius.user_management_system.entity.User;

@Mapper(componentModel = "spring")
public interface UserDTOMapper {
    UserDTOMapper INSTANCE = Mappers.getMapper(UserDTOMapper.class);

    default User mapToUser (UserDTO userDTO) {
        if (userDTO == null) {
            return null;
        }
        return new User(userDTO.id(), userDTO.firstName(), userDTO.lastName());
    }
}
