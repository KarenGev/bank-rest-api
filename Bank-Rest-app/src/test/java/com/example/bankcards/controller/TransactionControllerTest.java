package com.example.bankcards.controller;

import com.example.bankcards.dto.card.TransferRequest;
import com.example.bankcards.dto.card.TransferResponse;
import com.example.bankcards.entity.TransactionStatus;
import com.example.bankcards.security.UserDetailsServiceImpl;
import com.example.bankcards.security.jwt.JwtUtils;
import com.example.bankcards.service.TransactionService;
import com.example.bankcards.util.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
@Import(TestSecurityConfig.class)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private TransactionService transactionService;

    @MockBean
    private SecurityUtils securityUtils;

    @MockBean
    private JwtUtils jwtUtils;


    @MockBean
    private AuthenticationManager authenticationManager;

    @MockBean
    private UserDetailsServiceImpl userDetailsServiceImpl;

    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void transferMoney_Success() throws Exception {
        TransferResponse mockResponse = TransferResponse.builder()
                .transactionId("txn_12345")
                .fromCardMasked("**** **** **** 1234")
                .toCardMasked("**** **** **** 5678")
                .amount(BigDecimal.valueOf(1000))
                .status(TransactionStatus.SUCCESS)
                .timestamp(LocalDateTime.now())
                .build();

        when(transactionService.transferMoney(any(TransferRequest.class))).thenReturn(mockResponse);

        TransferRequest request = TransferRequest.builder()
                .fromCardNumber("4532015112830366")
                .toCardNumber("5555555555554444")
                .amount(BigDecimal.valueOf(1000))
                .build();

        mockMvc.perform(post("/api/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("txn_12345"))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    @WithMockUser(username = "testuser", roles = {"USER", "ADMIN"})
    void getTransactionHistory_UserAndAdmin() throws Exception {
        PageImpl<TransferResponse> mockPage = new PageImpl<>(
                List.of(TransferResponse.builder()
                        .transactionId("txn_1")
                        .amount(BigDecimal.valueOf(500))
                        .status(TransactionStatus.SUCCESS)
                        .build()),
                PageRequest.of(0, 10), 1
        );
        when(transactionService.getUserTransactionHistory(0, 10)).thenReturn(mockPage);

        mockMvc.perform(get("/api/transactions")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getTransactionDetails_Success() throws Exception {
        TransferResponse mockResponse = TransferResponse.builder()
                .transactionId("txn_12345")
                .status(TransactionStatus.SUCCESS)
                .build();

        when(transactionService.getTransactionDetails("txn_12345")).thenReturn(mockResponse);

        mockMvc.perform(get("/api/transactions/txn_12345"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("txn_12345"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void transferMoney_InvalidAmount_ValidationError() throws Exception {
        TransferRequest invalidRequest = TransferRequest.builder()
                .fromCardNumber("4532015112830366")
                .toCardNumber("5555555555554444")
                .amount(BigDecimal.valueOf(-100))
                .build();

        mockMvc.perform(post("/api/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("[amount: Сумма должна быть больше 5]"));
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void getTransactionHistory_NoAccess_Forbidden() throws Exception {
        mockMvc.perform(get("/api/transactions"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "USER")
    void getTransactionDetails_NotFound() throws Exception {
        when(transactionService.getTransactionDetails("nonexistent"))
                .thenThrow(new RuntimeException("Transaction not found"));

        mockMvc.perform(get("/api/transactions/nonexistent"))
                .andExpect(status().is5xxServerError())
                .andExpect(jsonPath("$.error").value("SERVER_ERROR"));
    }
}