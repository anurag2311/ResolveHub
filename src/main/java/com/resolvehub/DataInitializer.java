package com.resolvehub;

import java.time.*;
import java.util.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DataInitializer implements CommandLineRunner {
    private final UserRepository users;private final TicketRepository tickets;private final EventRepository events;private final PasswordEncoder passwords;private final boolean demo;private final String adminEmail;private final String adminPassword;
    public DataInitializer(UserRepository users,TicketRepository tickets,EventRepository events,PasswordEncoder passwords,@Value("${resolvehub.demo}") boolean demo,@Value("${ADMIN_EMAIL:admin@resolvehub.local}") String adminEmail,@Value("${ADMIN_PASSWORD:}") String adminPassword) {this.users=users;this.tickets=tickets;this.events=events;this.passwords=passwords;this.demo=demo;this.adminEmail=adminEmail;this.adminPassword=adminPassword;}
    @Override @Transactional public void run(String... args) {
        if(users.count()>0) {if(!demo&&users.findByEmailIgnoreCase("admin@resolvehub.demo").isPresent()) throw new IllegalStateException("Production mode must use a fresh database without demo accounts.");return;}
        if(!demo) {if(adminPassword.length()<12)throw new IllegalStateException("Set ADMIN_PASSWORD to at least 12 characters for first startup");add("Administrator",adminEmail,UserAccount.Role.ADMIN,"IT Operations",adminPassword);return;}
        UserAccount admin=add("Alex Morgan","admin@resolvehub.demo",UserAccount.Role.ADMIN,"IT Operations","ResolveHub123!");
        UserAccount support=add("Jordan Lee","support@resolvehub.demo",UserAccount.Role.SUPPORT,"IT Operations","ResolveHub123!");
        UserAccount employee=add("Taylor Wilson","employee@resolvehub.demo",UserAccount.Role.EMPLOYEE,"Engineering","ResolveHub123!");
        UserAccount sam=add("Sam Patel","sam@resolvehub.demo",UserAccount.Role.SUPPORT,"IT Operations","ResolveHub123!");
        UserAccount maya=add("Maya Chen","maya@resolvehub.demo",UserAccount.Role.EMPLOYEE,"Design","ResolveHub123!");
        UserAccount chris=add("Chris Evans","chris@resolvehub.demo",UserAccount.Role.EMPLOYEE,"Finance","ResolveHub123!");
        String[] titles={"Unable to connect to office VPN","Figma license renewal request","Laptop display flickering intermittently","New starter needs repository access","Email not syncing on mobile","Conference room Wi-Fi keeps disconnecting","Install Docker Desktop for development","Payroll portal account locked","External monitor not detected","Company intranet is unavailable","Request access to analytics workspace","Printer queue stuck on third floor","Microsoft Teams audio drops during calls","Password reset for finance account","Software center installation fails","Replace damaged laptop keyboard","Shared drive permissions missing","Slow internet in the east wing","Configure email on a new device","Upgrade memory for design workstation","Git client authentication issue","Restore access to project dashboard","VPN setup for remote onboarding","Calendar invitations not arriving"};
        Ticket.Category[] cats={Ticket.Category.NETWORK,Ticket.Category.SOFTWARE,Ticket.Category.HARDWARE,Ticket.Category.ACCESS,Ticket.Category.SOFTWARE,Ticket.Category.NETWORK,Ticket.Category.SOFTWARE,Ticket.Category.ACCESS,Ticket.Category.HARDWARE,Ticket.Category.NETWORK,Ticket.Category.ACCESS,Ticket.Category.HARDWARE};
        UserAccount[] requesters={employee,maya,chris};
        for(int i=0;i<titles.length;i++) {
            UserAccount requester=requesters[i%3];Ticket t=new Ticket();t.title=titles[i];t.description="I need help with this issue: "+titles[i]+". It started during my usual work today. I have tried restarting the application and checking the connection, but the issue persists. Please help me restore access to my work.";t.category=cats[i%cats.length];t.priority=Ticket.Priority.values()[i%4];t.requesterId=requester.getId();t.department=requester.getDepartment();t.assigneeId=i%5==0?null:i%2==0?support.getId():sam.getId();
            t.createdAt=Instant.now().minus(Duration.ofHours((i%7)*24L+2+i));t.updatedAt=t.createdAt.plusSeconds(1800);t.dueAt=t.createdAt.plus(Duration.ofHours(Ticket.slaHours(t.priority)));
            t.status=i>=12?Ticket.Status.RESOLVED:i%4==0?Ticket.Status.OPEN:i%4==1?Ticket.Status.IN_PROGRESS:Ticket.Status.WAITING;
            if(!t.isActive()) {t.resolvedAt=t.createdAt.plus(Duration.ofHours(2+i%8));t.updatedAt=t.resolvedAt;t.resolution="Verified the configuration, applied the approved fix, and confirmed normal operation with the requester.";}
            tickets.save(t);TicketEvent e=new TicketEvent(t,requester,"CREATED","Created this ticket");e.createdAt=t.createdAt;events.save(e);
            if(!t.isActive()) {TicketEvent done=new TicketEvent(t,support,"UPDATED","Resolved the issue and confirmed with the requester");done.createdAt=t.resolvedAt;events.save(done);}
        }
    }
    private UserAccount add(String name,String email,UserAccount.Role role,String department,String password) {UserAccount u=new UserAccount();u.name=name;u.email=email;u.role=role;u.department=department;u.passwordHash=passwords.encode(password);return users.save(u);}
}
