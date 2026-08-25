package com.c1632mjava.c1632mjava.Domain.Repositories;

import com.c1632mjava.c1632mjava.Domain.Entities.Chat;
import com.c1632mjava.c1632mjava.Domain.Entities.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatRepository extends JpaRepository<Chat, Long> {
    Page<Chat> findAllBySenderAndActiveIsTrue(User sender, Pageable paging);
    @Query("select c from Chat c where (c.sender = :sender or c.receiver = :receiver) and c.active = true order by c.date desc")
    Page<Chat> findAllActiveByUser(User sender, User receiver, Pageable paging);
    List<Chat> findAllBySenderOrReceiver(User sender, User receiver);
}
