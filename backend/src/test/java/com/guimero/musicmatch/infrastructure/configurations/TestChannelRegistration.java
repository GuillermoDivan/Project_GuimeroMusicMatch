package com.guimero.musicmatch.infrastructure.configurations;

import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.support.ChannelInterceptor;

final class TestChannelRegistration extends ChannelRegistration {
    ChannelInterceptor firstInterceptor() {
        return getInterceptors().getFirst();
    }
}
