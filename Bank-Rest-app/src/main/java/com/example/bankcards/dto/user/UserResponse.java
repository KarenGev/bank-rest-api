package com.example.bankcards.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Информация о пользователе")
public class UserResponse {

    @Schema(description = "ID пользователя", example = "1", readOnly = true)
    private Long userId;

    @Schema(description = "Логин", example = "admin", readOnly = true)
    private String username;

    @Schema(description = "Роли", example = "[\"ADMIN\"]")
    private List<String> roles;

    @Schema(description = "Дата регистрации", example = "2024-01-15T10:30:00")
    private LocalDateTime createdAt;
}
