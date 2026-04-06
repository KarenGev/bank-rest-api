package com.example.bankcards.service;

import com.example.bankcards.dto.card.CardFilter;
import com.example.bankcards.dto.card.CardResponse;
import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.User;
import com.example.bankcards.mapper.CardMapper;
import com.example.bankcards.repository.CardRepository;
import com.example.bankcards.repository.UserRepository;
import com.example.bankcards.util.CardNumberGenerator;
import com.example.bankcards.util.CardNumberUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.TestPropertySource;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(locations = "classpath:application-test.yml")
@Import(CardNumberGenerator.class)
@Tag("integration")
class CardServiceRepositoryTest {


    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private UserRepository userRepository;

    private CardService cardService;
    private CardNumberUtils cardNumberUtils;
    private User testUser;

    @BeforeEach
    void setUp() throws Exception {
        cardNumberUtils = new CardNumberUtils();
        Field secretKeyField = CardNumberUtils.class.getDeclaredField("secretKey");
        secretKeyField.setAccessible(true);
        secretKeyField.set(cardNumberUtils, "SuperSecretEncryptionKey1234567890ABCDEF");

        String uniqueUsername = "testuser_" + System.nanoTime();
        testUser = User.builder()
                .username(uniqueUsername)
                .password("testpass")
                .build();
        testUser = entityManager.persistAndFlush(testUser);

        CardMapper cardMapper = mock(CardMapper.class);

        when(cardMapper.toResponse(any(Card.class)))
                .thenAnswer(invocation -> {
                    Card card = invocation.getArgument(0);
                    return CardResponse.builder()
                            .cardId(card.getCardId())
                            .maskedCardNumber("**** **** **** " + card.getCardNumberHash().substring(0, 4))
                            .balance(card.getBalance())
                            .status(card.getStatus())
                            .build();
                });

        when(cardMapper.toResponsePage(any(Page.class)))
                .thenAnswer(invocation -> {
                    @SuppressWarnings("unchecked")
                    Page<Card> page = (Page<Card>) invocation.getArgument(0);
                    List<CardResponse> content = page.getContent().stream()
                            .map(card -> CardResponse.builder()
                                    .cardId(card.getCardId())
                                    .maskedCardNumber("**** **** **** " + card.getCardNumberHash().substring(0, 4))
                                    .balance(card.getBalance())
                                    .status(card.getStatus())
                                    .build())
                            .toList();
                    return new PageImpl<>(content, page.getPageable(), page.getTotalElements());
                });

        cardService = new CardService(
                cardRepository,
                userRepository,
                cardMapper,
                cardNumberUtils,
                new CardNumberGenerator()
        );
    }

    @Test
    @DisplayName("Создание карты - генерируется уникальный номер")
    void createCard_GeneratesUniqueNumber() {

        CardResponse result = cardService.create(testUser.getUsername());

        assertThat(result).isNotNull();


        assertThat(result.getMaskedCardNumber())
                .hasSize(19)
                .startsWith("**** **** **** ");

        assertThat(result.getStatus()).isEqualTo(CardStatus.ACTIVE);
        assertThat(result.getBalance()).isZero();

        entityManager.flush();
        entityManager.clear();
        Optional<Card> savedCard = cardRepository.findById(result.getCardId());
        assertThat(savedCard).isPresent();
        assertThat(savedCard.get().getBalance()).isZero();
    }

    @Test
    @DisplayName("✅ Пополнение - баланс увеличивается атомарно")
    void topUp_IncreasesBalanceAtomically() {
        Card card = createTestCard(testUser, "4532015112830366", BigDecimal.valueOf(1000));
        Long cardId = card.getCardId();

        cardService.topUp(cardId, BigDecimal.valueOf(500));

        entityManager.flush();
        entityManager.clear();

        Optional<Card> updated = cardRepository.findById(cardId);
        assertThat(updated.get().getBalance()).isEqualByComparingTo(BigDecimal.valueOf(1500));
    }

    @Test
    @DisplayName("Сумма пополнения < 0.01 - ошибка")
    void topUp_InvalidAmount_Fails() {
        Card card = createTestCard(testUser, "4532015112830366", BigDecimal.ZERO);
        Long cardId = card.getCardId();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> cardService.topUp(cardId, BigDecimal.valueOf(-1)))
                .withMessageContaining("Сумма пополнения должна быть > 0");
    }

    @Test
    @DisplayName("Карта заблокирована - пополнение невозможно")
    void topUp_BlockedCard_Fails() {
        Card card = createTestCard(testUser, "4532015112830366", BigDecimal.ZERO);
        card.setStatus(CardStatus.BLOCKED);
        entityManager.persistAndFlush(card);
        Long cardId = card.getCardId();

        assertThatIllegalStateException()
                .isThrownBy(() -> cardService.topUp(cardId, BigDecimal.valueOf(100)))
                .withMessageContaining("заблокирована");
    }

    @Test
    @DisplayName("Блокировка карты - статус меняется")
    void blockCard_ChangesStatus() {
        Card card = createTestCard(testUser, "4532015112830366", BigDecimal.valueOf(1000));
        Long cardId = card.getCardId();

        cardService.blockCard(cardId, testUser.getUsername());

        entityManager.flush();
        entityManager.clear();
        Optional<Card> blockedCard = cardRepository.findById(cardId);
        assertThat(blockedCard.get().getStatus()).isEqualTo(CardStatus.BLOCKED);
    }

    @Test
    @DisplayName("Активация карты - статус ACTIVE")
    void activateCard_SetsActiveStatus() {
        Card card = createTestCard(testUser, "4532015112830366", BigDecimal.ZERO);
        card.setStatus(CardStatus.BLOCKED);
        entityManager.persistAndFlush(card);
        Long cardId = card.getCardId();

        cardService.activateCard(cardId);

        entityManager.flush();
        entityManager.clear();
        Optional<Card> activeCard = cardRepository.findById(cardId);
        assertThat(activeCard.get().getStatus()).isEqualTo(CardStatus.ACTIVE);
    }

    @Test
    @DisplayName("Активация истекшей карты - статус EXPIRED")
    void activateCard_Expired_RemainsExpired() {
        Card card = createTestCard(testUser, "4532015112830366", BigDecimal.ZERO);
        card.setStatus(CardStatus.BLOCKED);
        card.setExpiryDate(LocalDateTime.now().minusDays(1));
        entityManager.persistAndFlush(card);
        Long cardId = card.getCardId();


        cardService.activateCard(cardId);

        entityManager.flush();
        entityManager.clear();
        Optional<Card> expiredCard = cardRepository.findById(cardId);
        assertThat(expiredCard.get().getStatus()).isEqualTo(CardStatus.EXPIRED);
    }

    @Test
    @DisplayName("Пагинация + фильтр по статусу")
    void findAll_WithFilterAndPagination() {
        createTestCard(testUser, "1111", BigDecimal.valueOf(100), CardStatus.ACTIVE);
        createTestCard(testUser, "2222", BigDecimal.valueOf(200), CardStatus.BLOCKED);
        createTestCard(testUser, "3333", BigDecimal.valueOf(300), CardStatus.ACTIVE);
        entityManager.flush();

        CardFilter filter = CardFilter.builder()
                .status(CardStatus.ACTIVE)
                .pageNumber(0)
                .pageSize(10)
                .build();

        var result = cardService.findAll(filter);

        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).allSatisfy(card ->
                assertThat(card.getStatus()).isEqualTo(CardStatus.ACTIVE));
    }

    private Card createTestCard(User user, String cardNumber, BigDecimal balance) {
        return createTestCard(user, cardNumber, balance, CardStatus.ACTIVE);
    }

    private Card createTestCard(User user, String cardNumber, BigDecimal balance, CardStatus status) {
        String cardHash = cardNumberUtils.hashCardNumber(cardNumber);
        String encrypted = cardNumberUtils.encryptCardNumber(cardNumber);

        Card card = Card.builder()
                .owner(user)
                .cardNumberEncrypted(encrypted)
                .cardNumberHash(cardHash)
                .balance(balance)
                .status(status)
                .build();
        return entityManager.persistAndFlush(card);
    }

}