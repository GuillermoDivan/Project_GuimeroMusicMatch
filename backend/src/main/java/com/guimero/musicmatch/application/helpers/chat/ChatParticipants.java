package com.guimero.musicmatch.application.helpers.chat;

import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.User;

/** Relación por identidad persistida; rol, actividad y errores siguen en cada operación. */
public final class ChatParticipants {
    private ChatParticipants() {}

    public static boolean contains(Chat chat, User user) {
        return chat.getSender().getUserId().equals(user.getUserId())
                || chat.getReceiver().getUserId().equals(user.getUserId());
    }
}
