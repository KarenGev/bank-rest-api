package com.example.bankcards.service;

import com.example.bankcards.dto.user.UserFilter;
import com.example.bankcards.dto.user.UserRequest;
import com.example.bankcards.dto.user.UserResponse;
import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.RoleType;
import com.example.bankcards.entity.User;
import com.example.bankcards.exception.EntityNotFoundException;
import com.example.bankcards.mapper.UserMapper;
import com.example.bankcards.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(locations = "classpath:application-test.yml")
@Tag("integration")
class UserServiceRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    private UserService userService;
    private UserMapper userMapper;

    @BeforeEach
    void setUp() {
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "BCrypt_" + inv.getArgument(0));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        userMapper = mock(UserMapper.class);
        when(userMapper.userToUserResponse(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    return UserResponse.builder()
                            .userId(user.getUserId())
                            .username(user.getUsername())
                            .roles(user.getRoles().stream().map(RoleType::name).toList())
                            .build();
                });

        when(userMapper.userRequestToUser(any(UserRequest.class)))
                .thenAnswer(invocation -> {
                    UserRequest request = invocation.getArgument(0);
                    Set<RoleType> roles = new HashSet<>();
                    roles.add(RoleType.valueOf(request.getRole()));
                    return User.builder()
                            .username(request.getUsername())
                            .password(request.getPassword())
                            .roles(roles)
                            .build();
                });

        userService = new UserService(userRepository, passwordEncoder, userMapper);
    }

    @Test
    @Transactional
    @DisplayName("✅ Создание пользователя - пароль хэшируется")
    void createUser_PasswordHashed() {
        UserRequest request = UserRequest.builder()
                .username("testuser")
                .password("password123")
                .role("USER")
                .build();

        UserResponse result = userService.create(request);

        assertThat(result.getUsername()).isEqualTo("testuser");
        assertThat(result.getRoles()).contains("USER");

        var savedUser = userRepository.findByUsername("testuser").get();
        assertThat(savedUser.getPassword()).isEqualTo("BCrypt_password123");
    }

    @Test
    @Transactional
    @DisplayName("Создание с существующим username - ошибка")
    void createUser_ExistingUsername_Fails() {
        entityManager.persistAndFlush(User.builder()
                .username("existing")
                .password("BCrypt_hashed")
                .roles(Set.of(RoleType.USER))
                .build());

        UserRequest request = UserRequest.builder()
                .username("existing")
                .password("newpass")
                .role("ADMIN")
                .build();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> userService.create(request))
                .withMessageContaining("уже занято");
    }

    @Test
    @Transactional
    @DisplayName("Обновление пользователя - копирует только non-null поля")
    void updateUser_CopyNonNullProperties() {
        var user = entityManager.persistAndFlush(User.builder()
                .username("olduser")
                .password("BCrypt_oldpass")
                .roles(Set.of(RoleType.USER))
                .build());

        UserRequest request = UserRequest.builder()
                .username("newuser")
                .password(null)
                .role("ADMIN")
                .build();

        UserResponse result = userService.update(user.getUserId(), request);

        assertThat(result.getUsername()).isEqualTo("newuser");
        assertThat(result.getRoles()).contains("ADMIN");

        var updated = userRepository.findById(user.getUserId()).get();
        assertThat(updated.getPassword()).isEqualTo("BCrypt_oldpass");
    }

    @Test
    @DisplayName("Фильтрация пользователей по username")
    void findAll_FilterByUsername() {
        userRepository.deleteAll();
        entityManager.flush();
        entityManager.clear();

        entityManager.persistAndFlush(User.builder()
                .username("admin123")
                .password("BCrypt_admin123")
                .roles(Set.of(RoleType.ADMIN))
                .build());
        entityManager.persistAndFlush(User.builder()
                .username("user456")
                .password("BCrypt_user456")
                .roles(Set.of(RoleType.USER))
                .build());
        entityManager.flush();

        UserFilter filter = UserFilter.builder()
                .username("admin")
                .pageSize(10)
                .pageNumber(0)
                .build();

        var result = userService.findAll(filter);
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getUsername()).contains("admin");
    }

    @Test
    @Transactional
    @DisplayName("Удаление пользователя БЕЗ активных карт - успешно удаляется")
    void deleteUser_WithoutActiveCards_SuccessfullyDeleted() {
        User user = entityManager.persistFlushFind(User.builder()
                .username("todelete")
                .password("BCrypt_pass")
                .roles(Set.of(RoleType.USER))
                .build());

        Card inactiveCard = Card.builder()
                .owner(user)
                .cardNumberHash("hash123")
                .cardNumberEncrypted("encrypted123")
                .status(CardStatus.BLOCKED)
                .balance(BigDecimal.ZERO)
                .expiryDate(LocalDateTime.now().plusYears(1))
                .build();
        entityManager.persistAndFlush(inactiveCard);

        userService.delete(user.getUserId());

        assertThat(userRepository.findById(user.getUserId())).isEmpty();
        assertThat(entityManager.find(Card.class, inactiveCard.getCardId())).isNull();
    }

    @Test
    @Transactional
    @DisplayName("Удаление пользователя С активными картами - бросает IllegalStateException")
    void deleteUser_WithActiveCards_ThrowsIllegalStateException() {
        User user = entityManager.persistFlushFind(User.builder()
                .username("user_with_active_card")
                .password("BCrypt_pass")
                .roles(Set.of(RoleType.USER))
                .build());

        Card activeCard = Card.builder()
                .owner(user)
                .cardNumberHash("hash456")
                .cardNumberEncrypted("encrypted456")
                .status(CardStatus.ACTIVE)
                .balance(BigDecimal.ZERO)
                .expiryDate(LocalDateTime.now().plusYears(1))
                .build();
        entityManager.persistAndFlush(activeCard);

        assertThatIllegalStateException()
                .isThrownBy(() -> userService.delete(user.getUserId()))
                .withMessageContaining("Нельзя удалить пользователя с активными картами");

        assertThat(userRepository.findById(user.getUserId())).isPresent();
        assertThat(entityManager.find(Card.class, activeCard.getCardId())).isNotNull();
    }

    @Test
    @Transactional
    @DisplayName("Удаление несуществующего пользователя - EntityNotFoundException")
    void deleteUser_NotFound_ThrowsEntityNotFoundException() {
        assertThatExceptionOfType(EntityNotFoundException.class)
                .isThrownBy(() -> userService.delete(999L))
                .withMessageContaining("не найден");
    }
}
