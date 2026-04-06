package com.example.bankcards.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Фильтр пользователей")
public class UserFilter {

    @Schema(description = "ID пользователя", example = "1")
    private Long userId;

    @Schema(description = "Фильтр по логину", example = "admin")
    private String username;

    @Schema(description = "Роль фильтр", example = "ADMIN")
    private String role;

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
