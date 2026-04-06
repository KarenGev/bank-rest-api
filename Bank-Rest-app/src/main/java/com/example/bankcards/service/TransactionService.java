package com.example.bankcards.service;

import com.example.bankcards.dto.card.TransferRequest;
import com.example.bankcards.dto.card.TransferResponse;
import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.Transaction;
import com.example.bankcards.entity.TransactionStatus;
import com.example.bankcards.exception.BankException;
import com.example.bankcards.exception.ErrorCode;
import com.example.bankcards.mapper.TransactionMapper;
import com.example.bankcards.repository.CardRepository;
import com.example.bankcards.repository.TransactionRepository;
import com.example.bankcards.util.CardNumberUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final CardNumberUtils cardNumberUtils;


    @Transactional(rollbackFor = Exception.class)
    public TransferResponse transferMoney(TransferRequest request) {
        log.info("Starting transfer: {} -> {} | amount: {}",
                maskCard(request.getFromCardNumber()),
                maskCard(request.getToCardNumber()),
                request.getAmount());

        String currentUsername = getCurrentUsername();

        Card fromCard = findAndValidateUserCard(request.getFromCardNumber(), currentUsername, "отправитель");
        Card toCard = findAndValidateUserCard(request.getToCardNumber(), currentUsername, "получатель");

        validateBusinessRules(fromCard, toCard, request.getAmount());

        Transaction transaction = createPendingTransaction(fromCard, toCard, request.getAmount());
        transactionRepository.save(transaction);

        try {
            performAtomicTransfer(fromCard, toCard, request.getAmount());

            transaction.setStatus(TransactionStatus.SUCCESS);
            transactionRepository.save(transaction);

            log.info("Transfer SUCCESS | ID: {} | {} -> {}",
                    transaction.getTransactionUuid(),
                    maskCard(fromCard.getCardNumberHash()),
                    maskCard(toCard.getCardNumberHash()));

            return transactionMapper.toTransferResponse(transaction);

        } catch (Exception e) {
            transaction.setStatus(TransactionStatus.FAILED);
            transaction.setDescription("Transfer failed: " + e.getMessage());
            transactionRepository.save(transaction);

            log.error("Transfer FAILED | ID: {} | Error: {}",
                    transaction.getTransactionUuid(), e.getMessage(), e);

            throw new BankException(ErrorCode.TRANSFER_FAILED,
                    "Перевод отменен: " + e.getMessage());
        }
    }


    @Transactional(readOnly = true)
    public Page<TransferResponse> getUserTransactionHistory(int page, int size) {
        String currentUsername = getCurrentUsername();
        log.debug("Getting transaction history | user: {} | page: {} | size: {}",
                currentUsername, page, size);

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Transaction> transactions = transactionRepository.findByUserUsername(currentUsername, pageable);

        log.debug("Returned {} transactions for user {}",
                transactions.getTotalElements(), currentUsername);
        return transactions.map(transactionMapper::toTransferResponse);
    }

    @Transactional(readOnly = true)
    public TransferResponse getTransactionDetails(String transactionUuid) {
        log.debug("🔍 Getting transaction details | UUID: {}", transactionUuid);

        Transaction transaction = transactionRepository.findByTransactionUuid(transactionUuid)
                .orElseThrow(() -> new BankException(ErrorCode.TRANSACTION_NOT_FOUND,
                        "Транзакция с ID '" + transactionUuid + "' не найдена"));

        String currentUsername = getCurrentUsername();
        if (!isUserTransaction(transaction, currentUsername)) {
            throw new BankException(ErrorCode.ACCESS_DENIED, "Нет доступа к транзакции");
        }

        return transactionMapper.toTransferResponse(transaction);
    }


    private String getCurrentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private Card findAndValidateUserCard(String cardNumber, String username, String cardRole) {
        String cardHash = cardNumberUtils.hashCardNumber(cardNumber);

        Card card = cardRepository.findByCardNumberHashAndOwnerUsername(cardHash, username)
                .orElseThrow(() -> new BankException(ErrorCode.CARD_NOT_FOUND,
                        String.format("Карта-%s '%s' не найдена или не ваша",
                                cardRole, maskCard(cardNumber))));

        if (!card.getStatus().equals(CardStatus.ACTIVE)) {
            throw new BankException(ErrorCode.CARD_INACTIVE,
                    String.format("Карта-%s не активна (статус: %s)", cardRole, card.getStatus()));
        }

        log.debug("Found {} card | ID: {} | Balance: {}",
                cardRole, card.getCardId(), card.getBalance());
        return card;
    }

    private void validateBusinessRules(Card fromCard, Card toCard, BigDecimal amount) {
        log.debug("Business validation | from: {} | to: {} | amount: {}",
                fromCard.getCardId(), toCard.getCardId(), amount);

        if (fromCard.getCardId().equals(toCard.getCardId())) {
            throw new BankException(ErrorCode.INVALID_TRANSFER, "Нельзя переводить на ту же карту");
        }

        if (amount.compareTo(BigDecimal.valueOf(5)) < 0) {
            throw new BankException(ErrorCode.INVALID_AMOUNT, "Минимальная сумма - 5 рублей");
        }

        if (fromCard.getBalance().compareTo(amount) < 0) {
            throw new BankException(ErrorCode.INSUFFICIENT_FUNDS,
                    String.format("Недостаточно средств. Баланс: %.2f | Нужно: %.2f ",
                            fromCard.getBalance(), amount));
        }
    }

    private Transaction createPendingTransaction(Card fromCard, Card toCard, BigDecimal amount) {
        return Transaction.builder()
                .fromCard(fromCard)
                .toCard(toCard)
                .amount(amount)
                .status(TransactionStatus.PENDING)
                .description(String.format("Transfer %s -> %s | %.2f RUB",
                        cardNumberUtils.maskCardNumber(fromCard.getCardNumberHash()),
                        cardNumberUtils.maskCardNumber(toCard.getCardNumberHash()),
                        amount))
                .build();
    }

    private void performAtomicTransfer(Card fromCard, Card toCard, BigDecimal amount) {

        fromCard.setBalance(fromCard.getBalance().subtract(amount));
        toCard.setBalance(toCard.getBalance().add(amount));

        cardRepository.saveAll(List.of(fromCard, toCard));

        log.debug("Transfer executed | from: #{} (-{}) | to: #{} (+{})",
                fromCard.getCardId(), amount, toCard.getCardId(), amount);
    }

    private boolean isUserTransaction(Transaction transaction, String username) {
        return transaction.getFromCard().getOwner().getUsername().equals(username) ||
                transaction.getToCard().getOwner().getUsername().equals(username);
    }

    private String maskCard(String cardNumberOrHash) {
        return cardNumberUtils.maskCardNumber(cardNumberOrHash);
    }

}

