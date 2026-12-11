package com.resolvehub;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="notifications",indexes=@Index(columnList="userId"))
public class Notification {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public Long userId;
    public Long ticketId;
    public String message;
    public boolean read=false;
    public Instant createdAt=Instant.now();
    protected Notification() {}
    public Notification(Long userId,Long ticketId,String message) { this.userId=userId;this.ticketId=ticketId;this.message=message; }
}
