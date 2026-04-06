package com.example.bankcards.dto.card;

import com.example.bankcards.entity.CardStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Полная информация о карте")
public class CardDetailsResponse {


    @Schema(description = "ID карты", example = "1")
    private Long cardId;

    @Schema(description = "Полный номер", example = "1234 5896 4781 3456")
    private String fullCardNumber;

    @Schema(description = "Владелец", example = "admin")
    private String ownerUsername;

    @Schema(description = "Срок действия", example = "2026-12-31T23:59:59")
    private LocalDateTime expiryDate;

    @Schema(description = "Статус", example = "ACTIVE")
    private CardStatus status;

    @Schema(description = "Баланс", example = "15000.50")
    private BigDecimal balance;

    @Schema(description = "Дата создания")
    private LocalDateTime createdAt;
}
