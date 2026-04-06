package com.example.bankcards.dto.card;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "Запрос обновления карты (номер и срок действия)")
public class CardRequest {

    @Schema(description = "Username владельца карты", example = "user132")
    private String username;

    @Pattern(regexp = "\\d{16}", message = "Номер карты должен содержать 16 цифр")
    @Schema(description = "Новый номер карты (только для обновления)", example = "1234567890123456")
    private String cardNumber;

    @Future(message = "Срок действия должен быть в будущем")
    @Schema(description = "Новый срок действия", example = "2026-12-31T23:59:59")
    private LocalDateTime expiryDate;
}
