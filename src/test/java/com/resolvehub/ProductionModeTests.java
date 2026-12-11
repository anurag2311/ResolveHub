package com.resolvehub;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:production-test;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.jpa.hibernate.ddl-auto=create-drop","resolvehub.demo=false","resolvehub.jwt-secret=test-only-random-signing-value-for-production-mode-at-least-sixty-four-characters","ADMIN_EMAIL=owner@example.com","ADMIN_PASSWORD=TestBootstrapPassword123!"})
class ProductionModeTests {
    @Autowired UserRepository users;
    @Autowired TicketRepository tickets;
    @Autowired AuthController auth;
    @Test void startsWithOnlyAnAdministratorAndNoDemoData() {
        assertEquals(1,users.count());assertEquals(0,tickets.count());
        assertEquals(UserAccount.Role.ADMIN,users.findByEmailIgnoreCase("owner@example.com").orElseThrow().role);
        assertTrue(users.findByEmailIgnoreCase("admin@resolvehub.demo").isEmpty());assertFalse(auth.config().get("demo"));
    }
    @Test void deploymentRejectsDefaultOrShortSigningSecret() {
        SecurityConfig security=new SecurityConfig();
        assertThrows(IllegalStateException.class,()->security.signingKey("too-short",false));
        assertNotNull(security.signingKey(java.util.Base64.getEncoder().encodeToString(new byte[32]),false));
        assertThrows(IllegalStateException.class,()->security.signingKey("local-demo-secret-change-before-deployment-64-characters-minimum-1234",false));
    }
}
