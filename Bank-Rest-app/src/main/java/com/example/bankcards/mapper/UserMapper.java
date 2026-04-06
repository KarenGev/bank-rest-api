package com.example.bankcards.mapper;

import com.example.bankcards.dto.user.UserRequest;
import com.example.bankcards.dto.user.UserResponse;
import com.example.bankcards.entity.RoleType;
import com.example.bankcards.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface UserMapper {

    @Mapping(target = "userId", source = "userId")
    UserResponse userToUserResponse(User user);

    default User userRequestToUser(UserRequest request) {
        Set<RoleType> roles = new HashSet<>();
        try {
            roles.add(RoleType.valueOf(request.getRole()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Неверная роль: " + request.getRole());
        }
        return User.builder()
                .username(request.getUsername())
                .password(request.getPassword())
                .roles(roles)
                .build();
    }

    default Set<RoleType> roleToRoles(RoleType role) {
        return Set.of(role);
    }

    default List<String> rolesToStrings(Set<RoleType> roles) {
        return roles.stream().map(Enum::name).toList();
    }
}
