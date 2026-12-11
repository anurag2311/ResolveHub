package com.resolvehub;

import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class KnowledgeBase {
    private final AuthController auth;
    public KnowledgeBase(AuthController auth) {this.auth=auth;}
    public record Article(int id,String title,String category,String summary,List<String> steps) {}
    public static final List<Article> ARTICLES=List.of(
        new Article(1,"Connect to the company VPN","NETWORK","Restore a secure connection when working remotely.",List.of("Confirm that your internet connection works without the VPN.","Open the approved VPN client and select your regional gateway.","Sign in with your company account and approve the MFA request.","If it still fails, capture the error code and raise a Network ticket. Never share your password or MFA codes.")),
        new Article(2,"Reset your account password","ACCESS","Get back into your workspace safely.",List.of("Visit your organization's official password reset portal.","Verify your identity with your registered authentication method.","Choose a unique passphrase and update saved credentials on your devices.","If your account remains locked, raise an Access ticket for identity verification.")),
        new Article(3,"Troubleshoot a slow laptop","HARDWARE","A short checklist before requesting a repair.",List.of("Save your work and restart the device.","Check available disk space and close unused applications.","Install approved operating system updates through the company software center.","Record the device asset tag and symptoms in a Hardware ticket.")),
        new Article(4,"Request licensed software","SOFTWARE","Install the right tools with an approved license.",List.of("Check the company software catalog for an approved version.","Include the product name, business purpose, and manager approval in your request.","Raise a Software ticket and wait for license approval.","Install only from the company software center.")),
        new Article(5,"Fix email synchronization","SOFTWARE","Restore missing or delayed messages.",List.of("Check your internet connection and the service status page.","Compare the desktop app with the official webmail portal.","Restart the app and check mailbox storage limits.","Raise a Software ticket with the affected device and time the issue began.")),
        new Article(6,"Report a suspicious message","ACCESS","Help protect your organization from phishing.",List.of("Do not click links, open attachments, or reply.","Use the mail client's Report phishing action if available.","Raise a Critical Access ticket if credentials may have been exposed.","Contact your security team through the published internal channel."))
    );
    @GetMapping("/api/knowledge") public List<Article> articles(@org.springframework.security.core.annotation.AuthenticationPrincipal org.springframework.security.oauth2.jwt.Jwt jwt) {auth.current(jwt);return ARTICLES;}
    public static Map<String,Object> suggest(String text) {
        String s=text.toLowerCase(Locale.ROOT);String category=s.matches("(?s).*(vpn|network|wifi|internet|connection).*")?"NETWORK":s.matches("(?s).*(password|access|login|locked|phishing|permission).*")?"ACCESS":s.matches("(?s).*(laptop|monitor|keyboard|printer|hardware).*")?"HARDWARE":"SOFTWARE";
        String priority=s.matches("(?s).*(phishing|breach|all users|company.wide|outage).*")?"CRITICAL":s.matches("(?s).*(blocked|cannot work|urgent).*")?"HIGH":"MEDIUM";
        return Map.of("mode","LOCAL_RULES","category",category,"priority",priority,"explanation","Suggested from keywords. Review the category and business impact before submitting.","articles",ARTICLES.stream().filter(a->a.category().equals(category)).toList());
    }
}
