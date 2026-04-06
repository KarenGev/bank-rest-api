package com.example.bankcards.dto.card;

import com.example.bankcards.entity.CardStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Фильтр карт")
public class CardFilter {

    @Schema(description = "Владелец карты", example = "user")
    private String owner;

    @Schema(description = "Маска номера карты", example = "1234")
    private String cardNumberMask;

    @Schema(description = "Статус", example = "ACTIVE")
    private CardStatus status;

    @NotNull
    @Min(0)
    @Max(1000)
    @Builder.Default
    @Schema(description = "Размер страницы", example = "10", defaultValue = "10")
    private Integer pageSize = 10;

    @NotNull
    @Min(0)
    @Builder.Default
    @Schema(description = "Номер страницы", example = "0", defaultValue = "0")
    private Integer pageNumber = 0;
}
