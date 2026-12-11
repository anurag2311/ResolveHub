package com.resolvehub;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.slf4j.LoggerFactory;

@Service
public class NotificationService {
    private final NotificationRepository notifications;private final UserRepository users;private final MailDelivery mail;
    public NotificationService(NotificationRepository notifications,UserRepository users,MailDelivery mail) {this.notifications=notifications;this.users=users;this.mail=mail;}
    public void send(Long userId,Long ticketId,String message) {notifications.save(new Notification(userId,ticketId,message));users.findById(userId).ifPresent(u->mail.send(u.getEmail(),message));}
}
@Service
class MailDelivery {
    private final JavaMailSender sender;private final boolean enabled;private final String from;
    MailDelivery(JavaMailSender sender,@Value("${resolvehub.mail.enabled}") boolean enabled,@Value("${resolvehub.mail.from}") String from) {this.sender=sender;this.enabled=enabled;this.from=from;}
    @Async public void send(String email,String message) {
        if(!enabled)return;
        try {var m=new SimpleMailMessage();m.setFrom(from);m.setTo(email);m.setSubject("ResolveHub · Ticket update");m.setText(message);sender.send(m);} catch(Exception e) {LoggerFactory.getLogger(MailDelivery.class).warn("Ticket email delivery failed: {}",e.getClass().getSimpleName());}
    }
}
