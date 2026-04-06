package com.example.bankcards.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Запрос создания пользователя")
public class UserRequest {

    @Schema(description = "Логин", example = "newadmin", required = true)
    @NotBlank
    private String username;

    @Schema(description = "Пароль", example = "Admin123!", required = true, writeOnly = true)
    @NotBlank
    private String password;

    @Schema(description = "Роль", example = "ADMIN", required = true, writeOnly = true)
    @NotBlank(message = "Роль обязательна")
    @Pattern(regexp = "ADMIN|USER", message = "Роль должна быть ADMIN или USER")
    private String role;
}
