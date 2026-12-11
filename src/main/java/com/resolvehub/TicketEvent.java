package com.resolvehub;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="ticket_history",indexes=@Index(columnList="ticketId"))
public class TicketEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public Long ticketId;
    public Long actorId;
    public String actorName;
    public String kind;
    @Column(length=8000) public String message;
    public Instant createdAt=Instant.now();
    protected TicketEvent() {}
    public TicketEvent(Ticket t,UserAccount actor,String kind,String message) {
        this.ticketId=t.id; this.actorId=actor==null?null:actor.getId();
        this.actorName=actor==null?"ResolveHub automation":actor.getName(); this.kind=kind; this.message=message;
    }
}
