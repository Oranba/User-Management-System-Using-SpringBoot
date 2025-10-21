package com.vicarius.user_management_system.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.factory.Mappers;

import com.vicarius.user_management_system.dto.UserDTO;
import com.vicarius.user_management_system.entity.User;

@Mapper(componentModel = "spring")
public interface UserDTOMapper {
    UserDTOMapper INSTANCE = Mappers.getMapper(UserDTOMapper.class);

    @Mappings({ @Mapping(target = "id", source = "id"), @Mapping(target = "firstName", source = "firstName"),
            @Mapping(target = "lastName", source = "lastName") })
    User mapToUser (UserDTO userDTO);
}
