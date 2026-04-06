package com.example.bankcards.dto.card;

import com.example.bankcards.entity.TransactionStatus;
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
@Schema(description = "Результат перевода", example = "{\"transactionId\":\"txn_123\", \"status\":\"SUCCESS\"}")
public class TransferResponse {

    @Schema(description = "ID операции")
    private String transactionId;

    @Schema(description = "С карты", example = "**** **** **** 3456")
    private String fromCardMasked;

    @Schema(description = "На карту", example = "**** **** **** 7654")
    private String toCardMasked;

    @Schema(description = "Сумма", example = "1000.50")
    private BigDecimal amount;

    @Schema(description = "Дата перевода")
    private LocalDateTime timestamp;

    @Schema(description = "Статус", example = "SUCCESS")
    private TransactionStatus status;
}
