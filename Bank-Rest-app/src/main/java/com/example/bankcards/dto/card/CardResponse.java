package com.example.bankcards.dto.card;


import com.example.bankcards.entity.CardStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;


@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Информация о карте")
public class CardResponse {

    @Schema(description = "ID карты", example = "1")
    private Long cardId;

    @Schema(description = "Маскированный номер", example = "**** **** **** 3456")
    private String maskedCardNumber;

    @Schema(description = "Статус", example = "ACTIVE")
    private CardStatus status;

    @Schema(description = "Баланс", example = "15000.50")
    private BigDecimal balance;

}
