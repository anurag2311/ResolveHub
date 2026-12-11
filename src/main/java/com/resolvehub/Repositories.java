package com.resolvehub;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

interface UserRepository extends JpaRepository<UserAccount,Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    List<UserAccount> findAllByOrderByNameAsc();
}
interface TicketRepository extends JpaRepository<Ticket,Long> { List<Ticket> findAllByOrderByUpdatedAtDesc(); }
interface EventRepository extends JpaRepository<TicketEvent,Long> { List<TicketEvent> findByTicketIdOrderByCreatedAtAsc(Long ticketId); }
interface NotificationRepository extends JpaRepository<Notification,Long> { List<Notification> findTop50ByUserIdOrderByCreatedAtDesc(Long userId); }
