package com.example.bankcards.service;

import com.example.bankcards.dto.card.TransferRequest;
import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.User;
import com.example.bankcards.exception.BankException;
import com.example.bankcards.mapper.TransactionMapper;
import com.example.bankcards.repository.CardRepository;
import com.example.bankcards.repository.TransactionRepository;
import com.example.bankcards.util.CardNumberUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(locations = "classpath:application-test.yml")
@Import(CardNumberUtils.class)
@Tag("integration")
class TransactionServiceRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    private TransactionService transactionService;

    @Autowired
    private CardNumberUtils cardNumberUtils;


    private User user;
    private Card fromCard, toCard;

    @BeforeEach
    void setUp() {
        String uniqueUsername = "testuser_" + System.nanoTime();

        user = User.builder()
                .username(uniqueUsername)
                .password("testpassword123")
                .build();
        user = entityManager.persistAndFlush(user);

        String fromCardNumber = "4532015112830366";
        String toCardNumber = "5555555555554444";

        fromCard = createCard(user, fromCardNumber, BigDecimal.valueOf(10000));
        toCard = createCard(user, toCardNumber, BigDecimal.ZERO);

        entityManager.flush();


        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getUsername(), null)
        );
        TransactionMapper transactionMapper = mock(TransactionMapper.class);

        transactionService = new TransactionService(
                cardRepository,
                transactionRepository,
                transactionMapper,
                cardNumberUtils

        );
    }

    private Card createCard(User user, String cardNumber, BigDecimal balance) {
        String cardHash = cardNumberUtils.hashCardNumber(cardNumber);
        String encrypted = cardNumberUtils.encryptCardNumber(cardNumber);

        Card card = Card.builder()
                .owner(user)
                .cardNumberEncrypted(encrypted)
                .cardNumberHash(cardHash)
                .balance(balance)
                .status(CardStatus.ACTIVE)
                .build();
        return entityManager.persistAndFlush(card);
    }

    @Test
    @DisplayName("Успешный перевод - балансы обновляются атомарно")
    void transferMoney_Success_UpdatesBalancesAtomically() {
        TransferRequest request = TransferRequest.builder()
                .fromCardNumber("4532015112830366")
                .toCardNumber("5555555555554444")
                .amount(BigDecimal.valueOf(1000))
                .build();

        transactionService.transferMoney(request);


        entityManager.flush();
        entityManager.clear();

        Optional<Card> updatedFrom = cardRepository.findByCardNumberHashAndOwnerUsername(
                cardNumberUtils.hashCardNumber("4532015112830366"), user.getUsername());
        Optional<Card> updatedTo = cardRepository.findByCardNumberHashAndOwnerUsername(
                cardNumberUtils.hashCardNumber("5555555555554444"), user.getUsername());

        assertThat(updatedFrom).isPresent();
        assertThat(updatedTo).isPresent();
        assertThat(updatedFrom.get().getBalance()).isEqualByComparingTo(BigDecimal.valueOf(9000));
        assertThat(updatedTo.get().getBalance()).isEqualByComparingTo(BigDecimal.valueOf(1000));
        assertThat(transactionRepository.count()).isGreaterThan(0);
    }

    @Test
    @DisplayName("Недостаточно средств - транзакция откатывается")
    void transferMoney_InsufficientFunds_Rollback() {
        TransferRequest request = TransferRequest.builder()
                .fromCardNumber("4532015112830366")
                .toCardNumber("5555555555554444")
                .amount(BigDecimal.valueOf(20000))
                .build();

        assertThatThrownBy(() -> transactionService.transferMoney(request))
                .isInstanceOf(BankException.class)
                .hasMessageContaining("Недостаточно средств");

        entityManager.clear();
        Optional<Card> unchangedFrom = cardRepository.findByCardNumberHashAndOwnerUsername(
                cardNumberUtils.hashCardNumber("4532015112830366"), user.getUsername());
        assertThat(unchangedFrom.get().getBalance()).isEqualByComparingTo(BigDecimal.valueOf(10000));
    }

    @Test
    @DisplayName(" Карта заблокирована - перевод невозможен")
    void transferMoney_BlockedCard_Fails() {
        fromCard.setStatus(CardStatus.BLOCKED);
        entityManager.persistAndFlush(fromCard);
        entityManager.clear();

        TransferRequest request = TransferRequest.builder()
                .fromCardNumber("4532015112830366")
                .toCardNumber("5555555555554444")
                .amount(BigDecimal.valueOf(100))
                .build();

        assertThatThrownBy(() -> transactionService.transferMoney(request))
                .isInstanceOf(BankException.class)
                .hasMessageContaining("Карта-отправитель не активна");
    }

    @Test
    @DisplayName("Перевод на свою же карту - запрещен")
    void transferMoney_SameCard_Fails() {
        TransferRequest request = TransferRequest.builder()
                .fromCardNumber("4532015112830366")
                .toCardNumber("4532015112830366")
                .amount(BigDecimal.valueOf(100))
                .build();

        assertThatThrownBy(() -> transactionService.transferMoney(request))
                .isInstanceOf(BankException.class)
                .hasMessageContaining("Нельзя переводить на ту же карту");
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.01, 1.0, 4.99})
    @DisplayName("Сумма меньше 5₽ - перевод отклоняется")
    void transferMoney_AmountBelowMinimum_Fails(double amountValue) {
        BigDecimal amount = BigDecimal.valueOf(amountValue);
        TransferRequest request = TransferRequest.builder()
                .fromCardNumber("4532015112830366")
                .toCardNumber("5555555555554444")
                .amount(amount)
                .build();

        assertThatThrownBy(() -> transactionService.transferMoney(request))
                .isInstanceOf(BankException.class)
                .hasMessageContaining("Минимальная сумма - 5 рублей");
    }

    @Test
    @DisplayName("Минимальная сумма 5₽ проходит успешно")
    void transferMoney_MinimumAmount_Success() {
        TransferRequest request = TransferRequest.builder()
                .fromCardNumber("4532015112830366")
                .toCardNumber("5555555555554444")
                .amount(BigDecimal.valueOf(5))
                .build();

        transactionService.transferMoney(request);

        entityManager.flush();
        entityManager.clear();

        Optional<Card> updatedFrom = cardRepository.findByCardNumberHashAndOwnerUsername(
                cardNumberUtils.hashCardNumber("4532015112830366"), user.getUsername());
        assertThat(updatedFrom.get().getBalance()).isEqualByComparingTo(BigDecimal.valueOf(9995));
    }
}
