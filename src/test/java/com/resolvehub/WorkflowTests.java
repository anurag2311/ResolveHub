package com.resolvehub;

import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.beans.factory.annotation.Autowired;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import tools.jackson.databind.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.datasource.url=jdbc:h2:mem:integration;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.jpa.hibernate.ddl-auto=create-drop","resolvehub.demo=true"})
class WorkflowTests {
    @LocalServerPort int port;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository users;
    @Autowired TicketRepository tickets;
    @Autowired SlaScheduler sla;
    @Autowired NotificationRepository notices;
    final HttpClient client=HttpClient.newHttpClient();
    HttpResponse<String> request(String method,String path,String token,Object body) throws Exception {
        var req=HttpRequest.newBuilder(URI.create("http://localhost:"+port+path)).header("Content-Type","application/json");
        if(token!=null)req.header("Authorization","Bearer "+token);
        return client.send(req.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
    }
    JsonNode json(HttpResponse<String> response,int status) {assertEquals(status,response.statusCode(),response.body());return mapper.readTree(response.body());}
    String login(String role) throws Exception {return json(request("POST","/api/auth/login",null,Map.of("email",role+"@resolvehub.demo","password","ResolveHub123!")),200).get("token").asText();}
    String register(String prefix) throws Exception {return json(request("POST","/api/auth/register",null,Map.of("email",prefix+UUID.randomUUID()+"@example.com","name","Test Employee","password","TestPassword123!","department","Engineering","role","ADMIN")),201).get("token").asText();}
    JsonNode create(String token,String title) throws Exception {return json(request("POST","/api/tickets",token,Map.of("title",title,"description","A real issue with detailed reproduction steps.","category","NETWORK","priority","HIGH")),201);}
    @Test void registrationNeverGrantsAdminAndRequiresAuthentication() throws Exception {
        assertEquals(401,request("GET","/api/tickets",null,null).statusCode());
        String employee=register("rbac");JsonNode me=json(request("GET","/api/auth/me",employee,null),200);assertEquals("EMPLOYEE",me.get("role").asText());assertFalse(me.has("passwordHash"));
        assertEquals(403,request("PATCH","/api/team/1",employee,Map.of("role","ADMIN","active",true)).statusCode());
        assertEquals(403,request("GET","/api/reports/tickets.csv",employee,null).statusCode());
        assertEquals(401,request("POST","/api/auth/login",null,Map.of("email","admin@resolvehub.demo","password","wrong")).statusCode());
    }
    @Test void completeTicketWorkflowAndOwnership() throws Exception {
        String owner=register("owner"),other=register("other"),support=login("support");JsonNode t=create(owner,"VPN failure in remote workspace");long id=t.get("id").asLong();
        assertEquals(403,request("GET","/api/tickets/"+id,other,null).statusCode());assertEquals(0,json(request("GET","/api/tickets",other,null),200).size());
        assertEquals(403,request("POST","/api/tickets/"+id+"/comments",other,Map.of("message","unauthorized")).statusCode());
        assertEquals(403,request("PATCH","/api/tickets/"+id,owner,Map.of("version",0,"status","RESOLVED","priority","HIGH","resolution","Attempted unauthorized change")).statusCode());
        json(request("POST","/api/tickets/"+id+"/comments",owner,Map.of("message","I tried another approved VPN gateway.")),201);
        long latestVersion=json(request("GET","/api/tickets/"+id,support,null),200).get("version").asLong();
        long assignee=users.findByEmailIgnoreCase("support@resolvehub.demo").orElseThrow().id;
        JsonNode assigned=json(request("PATCH","/api/tickets/"+id,support,Map.of("version",latestVersion,"status","IN_PROGRESS","priority","HIGH","assigneeId",assignee)),200);
        assertEquals("IN_PROGRESS",assigned.get("status").asText());assertEquals(409,request("PATCH","/api/tickets/"+id,support,Map.of("version",0,"status","WAITING","priority","HIGH")).statusCode());
        assertEquals(400,request("PATCH","/api/tickets/"+id,support,Map.of("version",assigned.get("version").asLong(),"status","RESOLVED","priority","HIGH")).statusCode());
        JsonNode resolved=json(request("PATCH","/api/tickets/"+id,support,Map.of("version",assigned.get("version").asLong(),"status","RESOLVED","priority","HIGH","assigneeId",assignee,"resolution","Updated the gateway configuration and verified connectivity.")),200);assertFalse(resolved.get("resolvedAt").isNull());
        assertTrue(json(request("GET","/api/tickets/"+id+"/events",owner,null),200).size()>=4);assertTrue(json(request("GET","/api/notifications",owner,null),200).size()>0);
        json(request("POST","/api/tickets/"+id+"/reopen",owner,null),200);JsonNode reopened=json(request("GET","/api/tickets/"+id,owner,null),200);assertEquals("OPEN",reopened.get("status").asText());assertTrue(reopened.get("resolvedAt").isNull());
        assertEquals(1,json(request("GET","/api/tickets?q=VPN%20failure&priority=HIGH",owner,null),200).size());
    }
    @Test void validationAndDocumentation() throws Exception {
        String token=login("admin");assertEquals(400,request("POST","/api/tickets",token,Map.of("title","","description","short","priority","HIGH","category","NETWORK")).statusCode());
        assertEquals(400,request("POST","/api/tickets",token,Map.of("title","Test","description","Long enough description for validation","priority","INVALID","category","NETWORK")).statusCode());
        JsonNode suggestion=json(request("POST","/api/assist",token,Map.of("text","VPN outage affecting all users")),200);assertEquals("NETWORK",suggestion.get("category").asText());assertEquals("CRITICAL",suggestion.get("priority").asText());
        assertEquals(200,request("GET","/actuator/health",null,null).statusCode());assertTrue(json(request("GET","/v3/api-docs",null,null),200).get("paths").has("/api/tickets"));
    }
    @Test void escalationsAreIdempotentAndDisabledUsersLoseAccess() throws Exception {
        String token=register("sla");long id=create(token,"Expired SLA integration test").get("id").asLong();Ticket t=tickets.findById(id).orElseThrow();t.dueAt=Instant.now().minusSeconds(60);tickets.saveAndFlush(t);
        sla.escalate();assertTrue(tickets.findById(id).orElseThrow().escalated);long count=notices.count();sla.escalate();assertEquals(count,notices.count());
        long uid=json(request("GET","/api/auth/me",token,null),200).get("id").asLong();json(request("PATCH","/api/team/"+uid,login("admin"),Map.of("role","EMPLOYEE","active",false)),200);assertEquals(401,request("GET","/api/tickets",token,null).statusCode());
    }
    @Test void exportsNeutralizeSpreadsheetFormulas() throws Exception {
        String token=login("admin");create(token,"=HYPERLINK(\"https://example.com\")");var response=request("GET","/api/reports/tickets.csv",token,null);assertEquals(200,response.statusCode());assertTrue(response.body().contains("\"'=HYPERLINK"));
    }
}
