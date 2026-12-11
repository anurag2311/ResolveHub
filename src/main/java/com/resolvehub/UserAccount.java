package com.resolvehub;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="users", uniqueConstraints=@UniqueConstraint(columnNames="email"))
public class UserAccount {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false) public String name;
    @Column(nullable=false) public String email;
    @Column(nullable=false) public String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable=false) public Role role=Role.EMPLOYEE;
    public String department="General";
    public boolean active=true;
    public Instant createdAt=Instant.now();
    public Long getId() {return id;}
    public String getName() {return name;}
    public String getEmail() {return email;}
    public String getPasswordHash() {return passwordHash;}
    public Role getRole() {return role;}
    public String getDepartment() {return department;}
    public boolean isActive() {return active;}
    public enum Role { ADMIN, SUPPORT, EMPLOYEE }
}
