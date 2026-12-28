package com.guimero.musicmatch.application.helpers.chat;

import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.User;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatParticipantsTest {
    @Test
    void bothPersistedParticipantIdsMatchButThirdPartiesDoNot() {
        Chat chat = new Chat();
        chat.setSender(User.builder().userId(7L).build());
        chat.setReceiver(User.builder().userId(8L).build());
        assertTrue(ChatParticipants.contains(chat, User.builder().userId(7L).build()));
        assertTrue(ChatParticipants.contains(chat, User.builder().userId(8L).build()));
        assertFalse(ChatParticipants.contains(chat, User.builder().userId(9L).build()));
    }
}
