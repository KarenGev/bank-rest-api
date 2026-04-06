package com.example.bankcards.dto.jwt;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Ответ авторизации")
public class JwtResponse {

    @Schema(description = "JWT токен")
    private String token;
}
