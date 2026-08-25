package com.c1632mjava.c1632mjava.Infrastructure.Controllers;

import com.c1632mjava.c1632mjava.Application.Security.SpotifyLinkIntentService;
import com.c1632mjava.c1632mjava.Application.Services.AccountReactivationService;
import com.c1632mjava.c1632mjava.Application.Services.ProfileImageService;
import com.c1632mjava.c1632mjava.Application.Validations.AuthService;
import com.c1632mjava.c1632mjava.Domain.Services.ChatService;
import com.c1632mjava.c1632mjava.Domain.Services.MatchService;
import com.c1632mjava.c1632mjava.Domain.Services.MessageService;
import com.c1632mjava.c1632mjava.Domain.Services.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ControllerSurfaceTest {
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ChatController chatController = new ChatController(mock(ChatService.class), mock(MessageService.class));
        MatchController matchController = new MatchController(mock(MatchService.class));
        UserController userController = new UserController(
                mock(UserService.class),
                mock(AuthService.class),
                mock(SpotifyLinkIntentService.class),
                mock(ProfileImageService.class),
                mock(AccountReactivationService.class));

        mockMvc = MockMvcBuilders.standaloneSetup(chatController, matchController, userController).build();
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
}
