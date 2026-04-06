package com.example.bankcards.service;

import com.example.bankcards.dto.user.UserFilter;
import com.example.bankcards.dto.user.UserRequest;
import com.example.bankcards.dto.user.UserResponse;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.RoleType;
import com.example.bankcards.entity.User;
import com.example.bankcards.exception.EntityNotFoundException;
import com.example.bankcards.mapper.UserMapper;
import com.example.bankcards.repository.UserRepository;
import com.example.bankcards.repository.UserSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;


@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final UserMapper userMapper;

    public Page<UserResponse> findAll(UserFilter filter) {
        Pageable pageable = PageRequest.of(
                filter.getPageNumber(),
                filter.getPageSize(),
                Sort.by("createdAt").descending()
        );

        Page<User> usersPage = userRepository.findAll(
                UserSpecification.withFilter(filter),
                pageable
        );
        log.debug("Found {} users | page={} size={}",
                usersPage.getTotalElements(), filter.getPageNumber(), filter.getPageSize());
        if (usersPage.getTotalElements() > 1000) {
            log.warn("Large user page: {} users", usersPage.getTotalElements());
        }

        return usersPage.map(userMapper::userToUserResponse);
    }

    public UserResponse findById(Long id) {
        return userRepository.findById(id)
                .map(userMapper::userToUserResponse)
                .orElseThrow(() -> new EntityNotFoundException("Пользователь с id=" + id + " не найден"));
    }


    @Transactional
    public UserResponse create(UserRequest request) {

        if (userRepository.findByUsername(request.getUsername()).isPresent()) {
            throw new IllegalArgumentException("Имя пользователя: '" + request.getUsername() + "' уже занято");
        }

        log.info("Creating user '{}'", request.getUsername());

        User user = userMapper.userRequestToUser(request);
        String hashedPassword = passwordEncoder.encode(request.getPassword());
        log.debug("Password hashed for user '{}'", request.getUsername());

        user.setPassword(hashedPassword);
        User saved = userRepository.save(user);

        log.info("User created successfully: id={}", saved.getUserId());
        return userMapper.userToUserResponse(saved);
    }

    @Transactional
    public UserResponse update(Long userId, UserRequest request) {
        log.info("Updating user id={}", userId);
        User existedUser = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Пользователь id=" + userId + " не найден"));


        if (request.getUsername() != null && !request.getUsername().equals(existedUser.getUsername())) {
            if (userRepository.findByUsername(request.getUsername()).isPresent()) {
                throw new IllegalArgumentException("Имя пользователя: '" + request.getUsername() + "' уже занято");
            }
            existedUser.setUsername(request.getUsername());
        }


        if (request.getRole() != null) {
            Set<RoleType> roles = new HashSet<>();
            roles.add(RoleType.valueOf(request.getRole()));
            existedUser.setRoles(roles);
        }


        if (request.getPassword() != null) {
            existedUser.setPassword(passwordEncoder.encode(request.getPassword()));
            log.debug("Password updated for user id={}", userId);
        }

        User saveUser = userRepository.save(existedUser);
        log.info("User updated: id={}", saveUser.getUserId());

        return userMapper.userToUserResponse(saveUser);
    }

    @Transactional
    public void delete(Long userId) {
        log.info("Deleting user #{}", userId);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Пользователь с id=" + userId + " не найден"));

        boolean hasActiveCards = user.getCards().stream()
                .anyMatch(card -> CardStatus.ACTIVE.equals(card.getStatus()));

        if (hasActiveCards) {
            throw new IllegalStateException("Нельзя удалить пользователя с активными картами");
        }

        userRepository.deleteById(userId);
        log.info("User #{} deleted", userId);
    }

}
