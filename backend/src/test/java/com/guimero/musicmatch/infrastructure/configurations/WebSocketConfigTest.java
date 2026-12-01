package com.guimero.musicmatch.infrastructure.configurations;

import com.guimero.musicmatch.infrastructure.auth.JwtService;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.User;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.Optional;
import java.nio.charset.StandardCharsets;

import static org.springframework.security.core.userdetails.User.withUsername;
import static org.springframework.security.core.userdetails.User.withUserDetails;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WebSocketConfigTest {
    private final JwtService jwt = mock(JwtService.class);
    private final UserDetailsService users = mock(UserDetailsService.class);
    private final ChatRepository chats = mock(ChatRepository.class);
    private ChannelInterceptor interceptor;
    private final UserDetails member = withUsername("member@example.com").password("unused").roles("USER").build();

    @BeforeEach
    void configure() {
        var registration = new TestChannelRegistration();
        new WebSocketConfig(jwt, users, chats).configureClientInboundChannel(registration);
        interceptor = registration.firstInterceptor();
    }

    @Test
    void connectRequiresBearer() {
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.CONNECT, null, null));
    }

    @Test
    void protocolErrorDoesNotExposeInternalExceptionDetails() {
        var result = new SafeStompErrorHandler().handleClientMessageProcessingError(null,
                new IllegalArgumentException("secret connection detail"));
        assertFalse(new String(result.getPayload(), StandardCharsets.UTF_8).contains("secret"));
        assertEquals("No se pudo completar la operación de la conversación.",
                StompHeaderAccessor.wrap(result).getMessage());
    }

    @Test
    void brokerErrorDoesNotExposeItsHeadersOrPayload() {
        var headers = StompHeaderAccessor.create(StompCommand.ERROR);
        headers.setMessage("secret header");
        var input = MessageBuilder.createMessage("secret payload".getBytes(StandardCharsets.UTF_8), headers.getMessageHeaders());
        var result = new SafeStompErrorHandler().handleErrorMessageToClient(input);
        assertFalse(new String(result.getPayload(), StandardCharsets.UTF_8).contains("secret"));
        assertEquals("No se pudo completar la operación de la conversación.",
                StompHeaderAccessor.wrap(result).getMessage());
    }

    @Test
    void connectAuthenticatesJwtAndRejectsInvalidDisabledAndAdminUsers() {
        when(jwt.getUsernameFromToken("test-token")).thenReturn(member.getUsername());
        when(users.loadUserByUsername(member.getUsername())).thenReturn(member);
        when(jwt.isTokenValid("test-token", member)).thenReturn(true);
        var connected = connect();
        assertEquals(member.getUsername(), StompHeaderAccessor.wrap(connected).getUser().getName());
        when(jwt.isTokenValid("test-token", member)).thenReturn(false);
        assertThrows(IllegalArgumentException.class, this::connect);
        var disabled = withUserDetails(member).disabled(true).build();
        when(users.loadUserByUsername(member.getUsername())).thenReturn(disabled);
        assertThrows(IllegalArgumentException.class, this::connect);
        var admin = withUserDetails(member).roles("ADMIN").build();
        when(users.loadUserByUsername(member.getUsername())).thenReturn(admin);
        when(jwt.isTokenValid("test-token", admin)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, this::connect);
    }

    @Test
    void sendSubscribeAndHistoryRequireActiveMembership() {
        when(chats.findById(41L)).thenReturn(Optional.of(chat(true, member.getUsername())));
        assertDoesNotThrow(() -> intercept(StompCommand.SEND, "/app/send/41", member));
        assertDoesNotThrow(() -> intercept(StompCommand.SEND, "/app/history/41", member));
        assertDoesNotThrow(() -> intercept(StompCommand.SUBSCRIBE, "/topic/chat/41", member));
        when(chats.findById(41L)).thenReturn(Optional.of(chat(true, "other@example.com")));
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.SEND, "/app/send/41", member));
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.SEND, "/app/history/41", member));
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.SUBSCRIBE, "/topic/chat/41", member));
        when(chats.findById(41L)).thenReturn(Optional.of(chat(false, member.getUsername())));
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.SEND, "/app/send/41", member));
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.SEND, "/app/history/41", member));
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.SUBSCRIBE, "/topic/chat/41", member));
    }

    @Test
    void unauthenticatedSendAndSubscribeAreDenied() {
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.SEND, "/app/send/41", null));
        assertThrows(IllegalArgumentException.class, () -> intercept(StompCommand.SUBSCRIBE, "/topic/chat/41", null));
    }

    @Test
    void deliveryReceiptAuthorizesTheChatIdNotTheMessageId() {
        when(chats.findById(41L)).thenReturn(Optional.of(chat(true, member.getUsername())));
        assertDoesNotThrow(() -> intercept(StompCommand.SEND, "/app/delivered/41/900", member));
        verify(chats).findById(41L);
        verify(chats, never()).findById(900L);
    }

    @Test
    void deliveryReceiptCannotUseMembershipOfAnUnrelatedChat() {
        when(chats.findById(41L)).thenReturn(Optional.of(chat(false, member.getUsername())));
        when(chats.findById(900L)).thenReturn(Optional.of(chat(true, member.getUsername())));
        assertThrows(IllegalArgumentException.class,
                () -> intercept(StompCommand.SEND, "/app/delivered/41/900", member));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "/app/send", "/app/send/", "/app/send/41/extra",
            "/app/unknown/41", "/topic/chat/41", "/app/send/-41", "/app/send/0",
            "/app/send/+41", "/app/send/9223372036854775808", "/app/history/41?x=1",
            "/app//send/41", "/app/delivered/41", "/app/delivered/41/",
            "/app/delivered/41/900/extra", "/app/delivered/41/not-a-number",
            "/app/delivered/41/0", "/app/delivered/41/-900",
            "/app/delivered/41/9223372036854775808"})
    void malformedSendDestinationsAreRejectedBeforeRepositoryAccess(String destination) {
        assertThrows(IllegalArgumentException.class,
                () -> intercept(StompCommand.SEND, destination, member));
        verifyNoInteractions(chats);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "/topic/chat", "/topic/chat/", "/topic/chat/41/extra",
            "/topic/chat/-41", "/topic/chat/0", "/topic/chat/+41", "/topic/chat/not-a-number",
            "/topic/chat/9223372036854775808", "/topic/chat/41?x=1", "/topic/unknown/41",
            "/app/send/41", "/user/other/queue/history", "/queue/history"})
    void malformedOrNonChatSubscriptionsAreRejectedBeforeRepositoryAccess(String destination) {
        assertThrows(IllegalArgumentException.class,
                () -> intercept(StompCommand.SUBSCRIBE, destination, member));
        verifyNoInteractions(chats);
    }

    @Test
    void authenticatedUsersCanSubscribeToTheirPrivateHistoryQueue() {
        assertDoesNotThrow(() -> intercept(StompCommand.SUBSCRIBE, "/user/queue/history", member));
        verifyNoInteractions(chats);
    }

    private Message<?> connect() {
        var headers = StompHeaderAccessor.create(StompCommand.CONNECT);
        headers.setNativeHeader("Authorization", "Bearer test-token");
        headers.setLeaveMutable(true);
        return interceptor.preSend(MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders()), null);
    }

    private Message<?> intercept(StompCommand command, String destination, UserDetails user) {
        var headers = StompHeaderAccessor.create(command);
        if (destination != null) headers.setDestination(destination);
        if (user != null) headers.setUser(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        headers.setLeaveMutable(true);
        return interceptor.preSend(MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders()), null);
    }

    private Chat chat(boolean active, String sender) {
        Chat chat = new Chat();
        chat.setChatId(41L);
        chat.setActive(active);
        chat.setSender(User.builder().userId(1L).email(sender).build());
        chat.setReceiver(User.builder().userId(2L).email("receiver@example.com").build());
        return chat;
    }

}
