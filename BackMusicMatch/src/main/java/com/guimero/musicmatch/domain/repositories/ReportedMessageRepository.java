package com.guimero.musicmatch.domain.repositories;

import com.guimero.musicmatch.domain.entities.ReportedMessage;
import com.guimero.musicmatch.domain.entities.Chat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface ReportedMessageRepository extends JpaRepository<ReportedMessage, Long> {
    void deleteAllByChat(Chat chat);
    Page<ReportedMessage> findAllByOrderByDateDesc(Pageable pageable);
}
