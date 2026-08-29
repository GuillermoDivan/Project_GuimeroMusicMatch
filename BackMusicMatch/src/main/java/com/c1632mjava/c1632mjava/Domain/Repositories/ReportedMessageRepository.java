package com.c1632mjava.c1632mjava.Domain.Repositories;

import com.c1632mjava.c1632mjava.Domain.Entities.ReportedMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface ReportedMessageRepository extends JpaRepository<ReportedMessage, Long> {
    Page<ReportedMessage> findAllByOrderByDateDesc(Pageable pageable);
}
