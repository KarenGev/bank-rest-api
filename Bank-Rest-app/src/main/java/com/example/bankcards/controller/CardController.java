package com.example.bankcards.controller;

import com.example.bankcards.dto.card.CardDetailsResponse;
import com.example.bankcards.dto.card.CardFilter;
import com.example.bankcards.dto.card.CardRequest;
import com.example.bankcards.dto.card.CardResponse;
import com.example.bankcards.service.CardService;
import com.example.bankcards.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
@Tag(name = "Карты")
@SecurityRequirement(name = "Bearer Authentication")
public class CardController {

    private final CardService cardService;
    private final SecurityUtils securityUtils;


    @GetMapping
    @Operation(summary = "Список карт (фильтр + пагинация)")
    @PreAuthorize("hasRole('ROLE_ADMIN') or hasRole('ROLE_USER')")
    public ResponseEntity<Page<CardResponse>> getAllCards(
            @Valid CardFilter filter, Authentication auth) {

        if (!securityUtils.isAdmin(auth)) {
            filter.setOwner(auth.getName());
        }

        return ResponseEntity.ok(cardService.findAll(filter));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Карта по ID")
    @PreAuthorize("hasRole('ROLE_ADMIN') or hasRole('ROLE_USER')")
    public ResponseEntity<CardResponse> getCard(@PathVariable Long id, Authentication auth) {
        String username = securityUtils.isAdmin(auth) ? null : auth.getName();

        return ResponseEntity.ok(cardService.findById(id, username));
    }

    @GetMapping("/{id}/details")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<CardDetailsResponse> getCardDetails(@PathVariable Long id, Authentication auth) {
        String username = securityUtils.isAdmin(auth) ? null : auth.getName();

        return ResponseEntity.ok(cardService.getCardDetails(id, username));
    }

    @PostMapping
    @Operation(summary = "Создать карту")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<CardResponse> createCard(@RequestParam String targetUsername) {
        checkTargetUsername(targetUsername);
        return ResponseEntity.ok(cardService.create(targetUsername));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить карту")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<CardResponse> updateCard(
            @PathVariable Long id, @Valid @RequestBody CardRequest request) {
        return ResponseEntity.ok(cardService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить карту")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteCard(@PathVariable Long id) {
        cardService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/block")
    @Operation(summary = "Заблокировать карту")
    @PreAuthorize("hasRole('ROLE_ADMIN') or hasRole('ROLE_USER')")
    public ResponseEntity<Void> blockCard(@PathVariable Long id, Authentication auth) {

        String username = securityUtils.isAdmin(auth) ? null : auth.getName();

        cardService.blockCard(id, username);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/activate")
    @Operation(summary = "Активировать карту")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public ResponseEntity<Void> activateCard(@PathVariable Long id) {
        cardService.activateCard(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/topup")
    @Operation(summary = "Пополнить карту")
    @PreAuthorize("hasAnyRole('ROLE_ADMIN', 'ROLE_USER')")
    public ResponseEntity<CardResponse> topUp(
            @PathVariable Long id,
            @RequestParam @DecimalMin("0.01") @DecimalMax("1000000.00") BigDecimal amount) {

        return ResponseEntity.ok(cardService.topUp(id, amount));
    }


    private void checkTargetUsername(String targetUsername) {
        if (!StringUtils.hasText(targetUsername)) {
            throw new IllegalArgumentException("Параметр targetUsername не может быть пустым");
        }
    }

}
