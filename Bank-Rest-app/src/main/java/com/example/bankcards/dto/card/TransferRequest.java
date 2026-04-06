package com.example.bankcards.dto.card;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Запрос перевода между картами")
public class TransferRequest {

    @NotBlank(message = "Номер карты отправителя обязателен")
    @Schema(description = "Номер своей карты-отправителя", example = "1234567890123456")
    private String fromCardNumber;

    @NotBlank(message = "Номер карты получателя обязателен")
    @Schema(description = "Номер своей карты-получателя", example = "9876543210987654")
    private String toCardNumber;

    @NotNull
    @Min(value = 5, message = "Сумма должна быть больше 5")
    @Schema(description = "Сумма перевода", example = "1000.50")
    private BigDecimal amount;
}
