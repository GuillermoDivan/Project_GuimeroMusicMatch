package com.guimero.musicmatch.infrastructure.configurations;

import com.guimero.musicmatch.infrastructure.auth.JwtService;
import com.guimero.musicmatch.domain.repositories.ChatRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private final JwtStompChannelInterceptor interceptor;

    public WebSocketConfig(JwtService jwtService, UserDetailsService userDetailsService, ChatRepository chatRepository) {
        interceptor = new JwtStompChannelInterceptor(jwtService, userDetailsService, chatRepository);
    }

    @Value("${app.cors.allowed-origin:http://localhost:4200}")
    private String allowedOrigin;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(interceptor);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.setErrorHandler(new SafeStompErrorHandler());
        registry.addEndpoint("/ws").setAllowedOriginPatterns(allowedOrigin).withSockJS();
    }
}
