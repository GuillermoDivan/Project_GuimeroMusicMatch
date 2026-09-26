package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.guimero.musicmatch.domain.entities.Chat;
import com.guimero.musicmatch.domain.entities.User;
import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {
    Page<Message> findByChat_ChatId(Long chatId, Pageable pageable);
    void deleteAllByChat(Chat chat);
    List<Message> findByChatAndAuthorNotAndReadAtIsNull(Chat chat, User author);
    long countByChatAndAuthorNotAndReadAtIsNull(Chat chat, User author);
}
