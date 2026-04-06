package com.example.bankcards.controller;

import com.example.bankcards.dto.user.UserFilter;
import com.example.bankcards.dto.user.UserRequest;
import com.example.bankcards.dto.user.UserResponse;
import com.example.bankcards.exception.EntityNotFoundException;
import com.example.bankcards.security.UserDetailsServiceImpl;
import com.example.bankcards.security.jwt.JwtUtils;
import com.example.bankcards.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import(TestSecurityConfig.class)
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;

    @MockBean
    private JwtUtils jwtUtils;

    @MockBean
    private UserDetailsServiceImpl userDetailsServiceImpl;

    @MockBean
    private AuthenticationManager authenticationManager;

    private UserResponse mockUserResponse;

    @BeforeEach
    void setUp() {
        mockUserResponse = UserResponse.builder()
                .userId(1L)
                .username("testuser")
                .roles(List.of("USER"))
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void createUser_AdminCanCreate() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        UserResponse mockResponse = UserResponse.builder()
                .userId(1L)
                .username("newuser")
                .roles(List.of("USER"))
                .createdAt(now)
                .build();

        when(userService.create(any(UserRequest.class))).thenReturn(mockResponse);

        mockMvc.perform(post("/api/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "newuser",
                                    "password": "pass123",
                                    "role": "USER"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.username").value("newuser"))
                .andExpect(jsonPath("$.roles[0]").value("USER"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void createUser_NonAdmin_Forbidden() throws Exception {
        mockMvc.perform(post("/api/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "testuser",
                                    "password": "testpass123",
                                    "role": "USER"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getUsers_ReturnsPagedUsers() throws Exception {

        Page<UserResponse> mockPage = new PageImpl<>(
                List.of(mockUserResponse),
                PageRequest.of(0, 10),
                1
        );

        when(userService.findAll(any(UserFilter.class))).thenReturn(mockPage);

        mockMvc.perform(get("/api/user")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].userId").value(1));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getUser_ExistingId_ReturnsUser() throws Exception {
        when(userService.findById(1L)).thenReturn(mockUserResponse);

        mockMvc.perform(get("/api/user/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(1));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getUser_NonExistingId_NotFound() throws Exception {
        when(userService.findById(999L)).thenThrow(new EntityNotFoundException("User with id 999 not found"));

        mockMvc.perform(get("/api/user/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void updateUser_ValidData_UpdatesUser() throws Exception {
        when(userService.update(eq(1L), any(UserRequest.class)))
                .thenReturn(mockUserResponse);

        mockMvc.perform(put("/api/user/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "updateduser",
                                    "password": "newpass123",
                                    "role": "USER"
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void createUser_InvalidData_BadRequest() throws Exception {
        mockMvc.perform(post("/api/user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void deleteUser_ExistingId_NoContent() throws Exception {
        mockMvc.perform(delete("/api/user/1"))
                .andExpect(status().isNoContent());
    }

}