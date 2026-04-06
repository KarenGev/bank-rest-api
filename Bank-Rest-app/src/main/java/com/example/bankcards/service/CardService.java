package com.example.bankcards.service;

import com.example.bankcards.dto.card.CardDetailsResponse;
import com.example.bankcards.dto.card.CardFilter;
import com.example.bankcards.dto.card.CardRequest;
import com.example.bankcards.dto.card.CardResponse;
import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.User;
import com.example.bankcards.exception.EntityNotFoundException;
import com.example.bankcards.mapper.CardMapper;
import com.example.bankcards.repository.CardRepository;
import com.example.bankcards.repository.CardSpecifications;
import com.example.bankcards.repository.UserRepository;
import com.example.bankcards.util.BeanUtils;
import com.example.bankcards.util.CardNumberGenerator;
import com.example.bankcards.util.CardNumberUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;


@Service
@RequiredArgsConstructor
@Slf4j
public class CardService {

    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final CardMapper cardMapper;
    private final CardNumberUtils cardNumberUtils;
    private final CardNumberGenerator cardNumberGenerator;

    @Transactional(readOnly = true)
    public Page<CardResponse> findAll(CardFilter filter) {

        log.debug("Finding cards p{} s{} status={}",
                filter.getPageNumber(), filter.getPageSize(), filter.getStatus());

        Pageable pageable = PageRequest.of(
                filter.getPageNumber(),
                filter.getPageSize(),
                Sort.by("createdAt").descending()
        );
        Specification<Card> spec = CardSpecifications.withFilter(
                filter.getOwner(),
                filter.getStatus(),
                filter.getCardNumberMask()
        );
        Page<Card> cardsPage = cardRepository.findAll(spec, pageable);
        log.info("Found {} cards (total {})",
                cardsPage.getNumberOfElements(), cardsPage.getTotalElements());

        return cardMapper.toResponsePage(cardsPage);
    }

    @Transactional(readOnly = true)
    public CardResponse findById(Long cardId, String currentUsername) {
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new EntityNotFoundException("Карта с id=" + cardId + " не найдена"));
        if (currentUsername != null) {
            checkCardAccess(card, currentUsername);
        }

        return cardMapper.toResponse(card);
    }

    @Transactional(readOnly = true)
    public CardDetailsResponse getCardDetails(Long cardId, String currentUsername) {
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new EntityNotFoundException("Карта с id=" + cardId + " не найдена"));
        if (currentUsername != null) {
            checkCardAccess(card, currentUsername);
        }
        CardDetailsResponse response = cardMapper.toDetailResponse(card);
        response.setFullCardNumber(cardNumberUtils.decryptCardNumber(card.getCardNumberEncrypted()));

        return response;
    }


    @Transactional
    public CardResponse create(String username) {
        User owner = getUserByUsername(username);

        String cardNumber;
        String cardNumberHash;
        do {
            cardNumber = cardNumberGenerator.generate();
            cardNumberHash = cardNumberUtils.hashCardNumber(cardNumber);
        } while (cardRepository.existsByCardNumberHash(cardNumberHash));

        log.info("Creating card for user '{}' | Generated: {}",
                owner.getUsername(), maskCardNumber(cardNumber));

        Card card = Card.builder()
                .cardNumberEncrypted(cardNumberUtils.encryptCardNumber(cardNumber))
                .cardNumberHash(cardNumberHash)
                .owner(owner)
                .build();

        Card savedCard = cardRepository.save(card);
        log.info("Card created: id={} | Mask: {} | Balance: {}",
                savedCard.getCardId(), maskCardNumber(cardNumber), savedCard.getBalance());

        return cardMapper.toResponse(savedCard);
    }

    @Transactional
    public CardResponse update(Long cardId, CardRequest request) {
        User owner = getUserByUsername(request.getUsername());
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new EntityNotFoundException("Карта не найдена"));

        log.info("Updating card #{} | number: {}, expiry: {}",
                cardId,
                request.getCardNumber() != null ? "✓" : "✗",
                request.getExpiryDate() != null ? "✓" : "✗");

        if (!card.getOwner().getUsername().equals(owner.getUsername())) {
            throw new EntityNotFoundException("Карта с id=" + cardId + " не принадлежит пользователю");
        }

        BeanUtils.copyNonNullProperties(request, card);

        if (request.getCardNumber() != null) {
            String newHash = cardNumberUtils.hashCardNumber(request.getCardNumber());
            if (!newHash.equals(card.getCardNumberHash()) &&
                    cardRepository.existsByCardNumberHash(newHash)) {
                throw new IllegalArgumentException("Карта с номером " + request.getCardNumber() + " уже существует");
            }
            card.setCardNumberEncrypted(cardNumberUtils.encryptCardNumber(request.getCardNumber()));
            card.setCardNumberHash(newHash);
        }

        Card savedCard = cardRepository.save(card);
        log.info("Card #{} updated", savedCard.getCardId());
        return cardMapper.toResponse(savedCard);
    }

    @Transactional
    public void delete(Long cardId) {
        log.info("Deleting card id={}", cardId);
        cardRepository.findById(cardId)
                .ifPresentOrElse(
                        card -> {
                            cardRepository.deleteById(cardId);
                            log.info("✅ Card #{} deleted", cardId);
                        },
                        () -> {
                            throw new EntityNotFoundException("Карта с id=" + cardId + " не найдена");
                        }
                );
    }

    @Transactional
    public void blockCard(Long cardId, String currentUsername) {
        Card card = cardRepository.findById(cardId)
                .orElseThrow(() -> new EntityNotFoundException("Карта с id=" + cardId + " не найдена"));
        if (currentUsername != null) {
            checkCardAccess(card, currentUsername);
        }
        card.setStatus(CardStatus.BLOCKED);
        cardRepository.save(card);
        log.info("Card #{} blocked", cardId);
    }

    @Transactional
    public void activateCard(Long cardId) {
        cardRepository.findById(cardId)
                .ifPresentOrElse(
                        card -> {
                            if (card.getExpiryDate().isBefore(LocalDateTime.now())) {
                                card.setStatus(CardStatus.EXPIRED);
                                log.warn("Card #{} expired - cannot activate", cardId);
                            } else {
                                card.setStatus(CardStatus.ACTIVE);
                                log.info("Card #{} activated", cardId);
                            }
                            cardRepository.save(card);
                        }, () -> {
                            throw new EntityNotFoundException("Карта с id=" + cardId + " не найдена");
                        }
                );
    }

    @Transactional
    public CardResponse topUp(Long cardId, BigDecimal amount) {
        log.info("Top-up card #{} amount={}", cardId, amount);

        validateAmount(amount);

        Card card = cardRepository.findByIdForUpdate(cardId)
                .orElseThrow(() -> new EntityNotFoundException("Карта с id=" + cardId + " не найдена"));

        if (card.getStatus() != CardStatus.ACTIVE) {
            throw new IllegalStateException("Карта #" + cardId + " заблокирована");
        }
        BigDecimal newBalance = card.getBalance().add(amount);
        if (newBalance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Баланс не может быть отрицательным");
        }
        card.setBalance(newBalance);
        Card savedCard = cardRepository.save(card);
        log.info("Card #{} topped up +{} new balance={}",
                cardId, amount, savedCard.getBalance());
        return cardMapper.toResponse(savedCard);
    }

    private User getUserByUsername(String targetUsername) {
        return userRepository.findByUsername(targetUsername)
                .orElseThrow(() -> new EntityNotFoundException("Пользователь '" + targetUsername + "' не найден"));
    }

    private String maskCardNumber(String cardNumber) {
        return cardNumberUtils.maskCardNumber(cardNumber);
    }

    private void checkCardAccess(Card card, String currentUsername) {
        if (!card.getOwner().getUsername().equals(currentUsername)) {
            throw new AccessDeniedException("Доступ запрещен, карта вам не принадлежит!");
        }
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сумма пополнения должна быть > 0");
        }
        if (amount.compareTo(new BigDecimal("1000000")) > 0) {
            throw new IllegalArgumentException("Максимальная сумма пополнения 1,000,000");
        }
    }

}
