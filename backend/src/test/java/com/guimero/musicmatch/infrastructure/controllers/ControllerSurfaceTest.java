package com.guimero.musicmatch.infrastructure.controllers;

import com.guimero.musicmatch.domain.dtos.RegistrationResponse;

import com.guimero.musicmatch.infrastructure.security.SpotifyLinkIntentService;
import com.guimero.musicmatch.application.helpers.account.AccountReactivationService;
import com.guimero.musicmatch.application.helpers.account.AdminInvitationService;
import com.guimero.musicmatch.application.helpers.account.PasswordRecoveryService;
import com.guimero.musicmatch.application.helpers.profile.ProfileImageService;
import com.guimero.musicmatch.infrastructure.auth.AuthService;
import com.guimero.musicmatch.domain.dtos.AuthResponse;
import com.guimero.musicmatch.domain.services.ChatService;
import com.guimero.musicmatch.domain.services.MatchService;
import com.guimero.musicmatch.domain.services.MessageService;
import com.guimero.musicmatch.domain.services.UserAccountService;
import com.guimero.musicmatch.domain.services.UserProfileService;
import com.guimero.musicmatch.domain.services.UserRelationshipService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

class ControllerSurfaceTest {
    private MockMvc mockMvc;
    private AuthService authService;
    private PasswordRecoveryService passwordRecoveryService;
    private AdminInvitationService adminInvitationService;

    @BeforeEach
    void setUp() {
        ChatController chatController = new ChatController(mock(ChatService.class), mock(MessageService.class));
        MatchController matchController = new MatchController(mock(MatchService.class));
        authService = mock(AuthService.class);
        passwordRecoveryService = mock(PasswordRecoveryService.class);
        adminInvitationService = mock(AdminInvitationService.class);
        UserController userController = new UserController(
                mock(UserProfileService.class),
                mock(UserAccountService.class),
                mock(UserRelationshipService.class),
                authService,
                mock(SpotifyLinkIntentService.class),
                mock(ProfileImageService.class),
                mock(AccountReactivationService.class));

        mockMvc = MockMvcBuilders.standaloneSetup(
                chatController,
                matchController,
                userController,
                new PasswordRecoveryController(passwordRecoveryService),
                new AdminInvitationController(adminInvitationService),
                new AdminInvitationAcceptanceController(adminInvitationService)).build();
    }

    @Test
    void doesNotExposeManualChatOrMatchCreation() throws Exception {
        mockMvc.perform(post("/chats")).andExpect(status().isNotFound());
        mockMvc.perform(post("/matches")).andExpect(status().isNotFound());
    }

    @Test
    void doesNotExposeUserDirectoryOrEmailLookup() throws Exception {
        mockMvc.perform(get("/users/all")).andExpect(status().isNotFound());
        mockMvc.perform(get("/users/email/test@example.com")).andExpect(status().isNotFound());
    }

    @Test
    void failedBlockActionExplainsTheFailure() throws Exception {
        mockMvc.perform(delete("/users/1/ban/2"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No pudimos bloquear a esta persona. Inténtalo de nuevo."));
    }

    @Test
    void exposesLocalAuthContractsWithExpectedStatusesAndBodies() throws Exception {
        when(authService.register(any(), any())).thenReturn(new RegistrationResponse(42L));
        when(authService.login(any(), any())).thenReturn(AuthResponse.builder()
                .access("access-token").refresh("refresh-token").userId(42L).role("USER").build());
        when(authService.refresh(eq("refresh-token"), any())).thenReturn(AuthResponse.builder()
                .access("new-access").refresh("new-refresh").userId(42L).role("USER").build());

        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","password":"password123","email":"ana@example.com","birthdate":"1990-01-01","photo":"/avatar.svg","gender":"FEMENINO","pronouns":"ella","description":"Description"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(42));
        mockMvc.perform(post("/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").value("access-token"))
                .andExpect(jsonPath("$.refresh").value("refresh-token"))
                .andExpect(jsonPath("$.role").value("USER"));
        mockMvc.perform(post("/users/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh\":\"refresh-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").value("new-access"));
        mockMvc.perform(post("/users/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh\":\"refresh-token\"}"))
                .andExpect(status().isNoContent());
        verify(authService).logout("refresh-token");
    }

    @Test
    void exposesRecoveryAndAdminInvitationContracts() throws Exception {
        mockMvc.perform(post("/users/password/forgot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@example.com\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(post("/users/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"reset-token\",\"newPassword\":\"password123\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/admin/invitations")
                        .principal(new UsernamePasswordAuthenticationToken("admin@example.com", "n/a"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@example.com\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(post("/admin/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"invite-token\",\"name\":\"Admin\",\"password\":\"password123\"}"))
                .andExpect(status().isNoContent());
        verify(passwordRecoveryService).request(any(), any());
        verify(passwordRecoveryService).reset(any(), any());
        verify(adminInvitationService).invite(any(), any(), any());
        verify(adminInvitationService).accept(any(), any());
    }
}
