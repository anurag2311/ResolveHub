package com.resolvehub;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="tickets", indexes={@Index(columnList="status"),@Index(columnList="requesterId"),@Index(columnList="dueAt")})
public class Ticket {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Version public Long version;
    @Column(nullable=false,length=180) public String title;
    @Column(nullable=false,length=8000) public String description;
    @Enumerated(EnumType.STRING) @Column(nullable=false) public Status status=Status.OPEN;
    @Enumerated(EnumType.STRING) @Column(nullable=false) public Priority priority=Priority.MEDIUM;
    @Enumerated(EnumType.STRING) @Column(nullable=false) public Category category=Category.SOFTWARE;
    @Column(nullable=false) public Long requesterId;
    public Long assigneeId;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="requesterId",insertable=false,updatable=false,nullable=false)
    private UserAccount requester;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="assigneeId",insertable=false,updatable=false)
    private UserAccount assignee;
    public String department;
    public Instant createdAt=Instant.now();
    public Instant updatedAt=Instant.now();
    public Instant dueAt;
    public Instant resolvedAt;
    public boolean escalated=false;
    @Column(length=8000) public String resolution;
    public enum Status { OPEN, IN_PROGRESS, WAITING, RESOLVED, CLOSED }
    public enum Priority { LOW, MEDIUM, HIGH, CRITICAL }
    public enum Category { HARDWARE, SOFTWARE, NETWORK, ACCESS, OTHER }
    public static int slaHours(Priority priority) { return switch(priority) { case CRITICAL -> 4; case HIGH -> 8; case MEDIUM -> 24; case LOW -> 72; }; }
    public boolean isActive() { return status!=Status.RESOLVED && status!=Status.CLOSED; }
}
