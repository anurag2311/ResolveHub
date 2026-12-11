package com.resolvehub;

import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Configuration;

@Configuration @EnableScheduling @EnableAsync class AutomationConfig {}
@Component
public class SlaScheduler {
    private final TicketRepository tickets;private final UserRepository users;private final EventRepository events;private final NotificationService notifications;
    public SlaScheduler(TicketRepository tickets,UserRepository users,EventRepository events,NotificationService notifications) {this.tickets=tickets;this.users=users;this.events=events;this.notifications=notifications;}
    @Scheduled(fixedDelay=60000,initialDelay=60000) @Transactional
    public void escalate() {
        for(Ticket t:tickets.findAll()) if(t.isActive()&&!t.escalated&&t.dueAt.isBefore(Instant.now())) {
            t.escalated=true;t.updatedAt=Instant.now();events.save(new TicketEvent(t,null,"ESCALATED","Resolution SLA breached; administrators notified"));
            users.findAll().stream().filter(u->u.isActive()&&u.getRole()==UserAccount.Role.ADMIN).forEach(u->notifications.send(u.getId(),t.id,"SLA breached for RH-"+t.id+": "+t.title));
        }
    }
}
