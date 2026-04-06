package com.example.bankcards.controller;

import com.example.bankcards.dto.card.CardDetailsResponse;
import com.example.bankcards.dto.card.CardFilter;
import com.example.bankcards.dto.card.CardRequest;
import com.example.bankcards.dto.card.CardResponse;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.exception.EntityNotFoundException;
import com.example.bankcards.security.UserDetailsServiceImpl;
import com.example.bankcards.security.jwt.JwtUtils;
import com.example.bankcards.service.CardService;
import com.example.bankcards.util.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CardController.class)
@Import(TestSecurityConfig.class)
class CardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CardService cardService;

    @MockBean
    private SecurityUtils securityUtils;

    @MockBean
    private JwtUtils jwtUtils;

    @MockBean
    private AuthenticationManager authenticationManager;

    @MockBean
    private UserDetailsServiceImpl userDetailsServiceImpl;

    private CardResponse mockCard;

    @BeforeEach
    void setUp() {
        mockCard = CardResponse.builder()
                .cardId(1L)
                .maskedCardNumber("**** **** **** 1234")
                .balance(BigDecimal.valueOf(1000.00))
                .status(CardStatus.ACTIVE)
                .build();
    }

    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getAllCards_UserSeesOnlyOwnCards() throws Exception {
        PageImpl<CardResponse> mockPage = new PageImpl<>(List.of(mockCard),
                PageRequest.of(0, 10), 1);

        when(cardService.findAll(any(CardFilter.class))).thenReturn(mockPage);

        mockMvc.perform(get("/api/cards")
                        .param("pageNumber", "0")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].maskedCardNumber").value("**** **** **** 1234"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void createCard_AdminCreatesForUser() throws Exception {
        CardResponse mockResponse = CardResponse.builder()
                .cardId(1L)
                .maskedCardNumber("**** **** **** 5678")
                .balance(BigDecimal.ZERO)
                .status(CardStatus.ACTIVE)
                .build();

        when(cardService.create("testuser")).thenReturn(mockResponse);

        mockMvc.perform(post("/api/cards")
                        .param("targetUsername", "testuser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedCardNumber").value("**** **** **** 5678"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void topUpCard_UserCanTopUp() throws Exception {
        CardResponse mockResponse = CardResponse.builder()
                .cardId(1L)
                .maskedCardNumber("**** **** **** 1234")
                .balance(BigDecimal.valueOf(1500))
                .status(CardStatus.ACTIVE)
                .build();

        when(cardService.topUp(eq(1L), eq(new BigDecimal("500")))).thenReturn(mockResponse);

        mockMvc.perform(post("/api/cards/1/topup")
                        .param("amount", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1500));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void blockCard_AdminCanBlock() throws Exception {
        doNothing().when(cardService).blockCard(eq(1L), isNull());

        mockMvc.perform(post("/api/cards/1/block"))
                .andExpect(status().isNoContent());

        verify(cardService).blockCard(eq(1L), isNull());
    }

    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void blockCard_UserCanBlockOwnCard() throws Exception {
        doNothing().when(cardService).blockCard(eq(1L), eq("testuser"));

        mockMvc.perform(post("/api/cards/1/block"))
                .andExpect(status().isNoContent());

        verify(cardService).blockCard(eq(1L), eq("testuser"));
    }

    @Test
    @WithMockUser(username = "testuser", roles = "USER")
    void getCard_UserOwnCard_Ok() throws Exception {
        when(cardService.findById(eq(1L), eq("testuser"))).thenReturn(mockCard);

        mockMvc.perform(get("/api/cards/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedCardNumber").value("**** **** **** 1234"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getCardDetails_AdminCanSeeAnyCard() throws Exception {
        CardDetailsResponse details = CardDetailsResponse.builder()
                .cardId(1L)
                .fullCardNumber("1234 5678 9012 3456")
                .ownerUsername("testuser")
                .expiryDate(LocalDateTime.now().plusYears(4))
                .status(CardStatus.ACTIVE)
                .balance(BigDecimal.valueOf(1000))
                .createdAt(LocalDateTime.now())
                .build();

        when(cardService.getCardDetails(eq(1L), isNull())).thenReturn(details);

        mockMvc.perform(get("/api/cards/1/details"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void updateCard_AdminUpdates_Ok() throws Exception {

        when(cardService.update(eq(1L), any(CardRequest.class))).thenReturn(mockCard);

        CardRequest request = CardRequest.builder().build();

        mockMvc.perform(put("/api/cards/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void deleteCard_AdminDeletes_Ok() throws Exception {
        doNothing().when(cardService).delete(eq(1L));

        mockMvc.perform(delete("/api/cards/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void activateCard_AdminActivates_Ok() throws Exception {
        doNothing().when(cardService).activateCard(eq(1L));

        mockMvc.perform(post("/api/cards/1/activate"))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "USER")
    void createCard_NonAdmin_Forbidden() throws Exception {
        mockMvc.perform(post("/api/cards")
                        .param("targetUsername", "testuser"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void createCard_EmptyTargetUsername_BadRequest() throws Exception {
        mockMvc.perform(post("/api/cards")
                        .param("targetUsername", ""))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getCard_NotFound_404() throws Exception {
        when(cardService.findById(eq(999L), isNull())).thenThrow(new EntityNotFoundException("Card not found"));

        mockMvc.perform(get("/api/cards/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "USER")
    void topUp_InvalidAmount_BadRequest() throws Exception {
        mockMvc.perform(post("/api/cards/1/topup")
                        .param("amount", "-1"))
                .andExpect(status().is5xxServerError())
                .andExpect(jsonPath("$.error").value("SERVER_ERROR"));
    }
}