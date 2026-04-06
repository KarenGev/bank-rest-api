package com.example.bankcards.dto.jwt;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Запрос авторизации")
public class JwtRequest {

    @NotBlank
    @Schema(description = "Логин", example = "admin")
    private String username;

    @NotBlank
    @Schema(description = "Пароль", example = "password", writeOnly = true)
    private String password;
}
