package com.guimero.musicmatch.application.configurations;

import com.guimero.musicmatch.application.validations.JwtService;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;
    private final ChatRepository chatRepository;

    @Autowired
    public WebSocketConfig(JwtService jwtService,
                           UserDetailsService userDetailsService,
                           ChatRepository chatRepository) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.chatRepository = chatRepository;
    }

    @Value("${app.cors.allowed-origin:http://localhost:4200}")
    private String allowedOrigin;

    @Override
    public void configureMessageBroker (MessageBrokerRegistry config) {
         config.enableSimpleBroker("/topic", "/queue");
         config.setApplicationDestinationPrefixes("/app");
         config.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new JwtStompChannelInterceptor());
    }

    @Override
    public void registerStompEndpoints (StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").
                setAllowedOriginPatterns(allowedOrigin).withSockJS();
    }

    private final class JwtStompChannelInterceptor implements ChannelInterceptor {
        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
                    message, StompHeaderAccessor.class);

            if (accessor == null || accessor.getCommand() == null) {
                return message;
            }

            if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                accessor.setUser(authenticate(accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION)));
            } else if (StompCommand.SEND.equals(accessor.getCommand())) {
                Authentication authentication = currentAuthentication(accessor);
                assertChatParticipant(authentication, chatIdFrom(accessor.getDestination(), StompCommand.SEND));
            } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                Authentication authentication = currentAuthentication(accessor);
                if (!"/user/queue/history".equals(accessor.getDestination())) {
                    assertChatParticipant(authentication,
                            chatIdFrom(accessor.getDestination(), StompCommand.SUBSCRIBE));
                }
            }

            return message;
        }

        private Authentication authenticate(String authorization) {
            if (authorization == null || !authorization.startsWith("Bearer ")) {
                throw new IllegalArgumentException("Missing WebSocket bearer token");
            }

            String token = authorization.substring(7);
            String username = jwtService.getUsernameFromToken(token);
            UserDetails user = userDetailsService.loadUserByUsername(username);

             if (!user.isEnabled() || !jwtService.isTokenValid(token, user)) {
                throw new IllegalArgumentException("Invalid WebSocket bearer token");
            }

            if (user.getAuthorities().stream().anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()))) {
                throw new IllegalArgumentException("Los administradores no participan en chats");
            }

            return new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        }

        private Authentication currentAuthentication(StompHeaderAccessor accessor) {
            if (!(accessor.getUser() instanceof Authentication authentication)) {
                throw new IllegalArgumentException("Unauthenticated WebSocket message");
            }
            return authentication;
        }

        private Long chatIdFrom(String destination, StompCommand command) {
            if (destination == null) {
                throw new IllegalArgumentException("Missing chat destination");
            }

            String[] segments = destination.split("/", -1);
            if (segments.length >= 4 && segments[0].isEmpty()) {
                if (command == StompCommand.SEND && "app".equals(segments[1])) {
                    if (segments.length == 4
                            && ("send".equals(segments[2]) || "history".equals(segments[2]))) {
                        return positiveId(segments[3]);
                    }
                    if (segments.length == 5 && "delivered".equals(segments[2])) {
                        positiveId(segments[4]);
                        return positiveId(segments[3]);
                    }
                } else if (command == StompCommand.SUBSCRIBE && segments.length == 4
                        && "topic".equals(segments[1]) && "chat".equals(segments[2])) {
                    return positiveId(segments[3]);
                }
            }
            throw new IllegalArgumentException("Invalid chat destination");
        }

        private Long positiveId(String segment) {
            if (!segment.matches("[0-9]+")) {
                throw new IllegalArgumentException("Invalid chat destination");
            }
            try {
                long id = Long.parseLong(segment);
                if (id < 1) {
                    throw new IllegalArgumentException("Invalid chat destination");
                }
                return id;
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid chat destination", exception);
            }
        }

        private void assertChatParticipant(Authentication authentication, Long chatId) {
            Chat chat = chatRepository.findById(chatId)
                    .filter(currentChat -> Boolean.TRUE.equals(currentChat.getActive()))
                    .orElseThrow(() -> new IllegalArgumentException("Inactive or missing chat"));

            String email = authentication.getName();
            boolean participant = email.equals(chat.getSender().getEmail())
                    || email.equals(chat.getReceiver().getEmail());

            if (!participant) {
                throw new IllegalArgumentException("User is not a chat participant");
            }
        }
    }
}
