package com.resolvehub;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api")
public class ApiController {
    @org.springframework.beans.factory.annotation.Value("${resolvehub.public-demo}") private boolean publicDemo;
    private final AuthController auth;private final TicketService service;private final UserRepository users;private final NotificationRepository notifications;
    public ApiController(AuthController auth,TicketService service,UserRepository users,NotificationRepository notifications) {this.auth=auth;this.service=service;this.users=users;this.notifications=notifications;}
    public record CreateTicket(@NotBlank @Size(max=180) String title,@NotBlank @Size(min=15,max=8000) String description,@NotNull Ticket.Priority priority,@NotNull Ticket.Category category) {}
    public record UpdateTicket(@NotNull Long version,@NotNull Ticket.Status status,@NotNull Ticket.Priority priority,Long assigneeId,@Size(max=8000) String resolution) {}
    record Comment(@NotBlank @Size(max=8000) String message) {}
    record Suggest(@NotBlank @Size(max=8000) String text) {}
    record UserUpdate(@NotNull UserAccount.Role role,@NotNull Boolean active) {}
    @GetMapping("/tickets") public List<Map<String,Object>> tickets(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="") String status,@RequestParam(defaultValue="") String priority,@RequestParam(defaultValue="") String category,@RequestParam(defaultValue="") String department,@RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate to,@RequestParam(defaultValue="false") boolean mine) {
        UserAccount u=auth.current(jwt);String query=q.toLowerCase(Locale.ROOT);
        return service.visible(u).stream().filter(t->(t.title+" "+t.description+" RH-"+String.format("%04d",t.id)).toLowerCase(Locale.ROOT).contains(query)).filter(t->status.isBlank()||t.status.name().equals(status)).filter(t->priority.isBlank()||t.priority.name().equals(priority)).filter(t->category.isBlank()||t.category.name().equals(category)).filter(t->department.isBlank()||t.department.equalsIgnoreCase(department)).filter(t->from==null||!t.createdAt.isBefore(from.atStartOfDay(ZoneOffset.UTC).toInstant())).filter(t->to==null||t.createdAt.isBefore(to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant())).filter(t->!mine||Objects.equals(t.assigneeId,u.getId())).map(service::view).toList();
    }
    @PostMapping("/tickets") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody CreateTicket req) {return service.view(service.create(req,auth.current(jwt)));}
    @GetMapping("/tickets/{id}") public Map<String,Object> ticket(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt) {return service.view(service.get(id,auth.current(jwt)));}
    @PatchMapping("/tickets/{id}") public Map<String,Object> update(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody UpdateTicket req) {return service.view(service.update(id,req,auth.current(jwt)));}
    @PostMapping("/tickets/{id}/reopen") public Map<String,Object> reopen(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt) {return service.view(service.reopen(id,auth.current(jwt)));}
    @GetMapping("/tickets/{id}/events") public List<TicketEvent> events(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt) {return service.history(id,auth.current(jwt));}
    @PostMapping("/tickets/{id}/comments") @ResponseStatus(HttpStatus.CREATED) public TicketEvent comment(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Comment req) {return service.comment(id,req.message(),auth.current(jwt));}
    @PostMapping("/assist") public Map<String,Object> suggest(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody Suggest req) {auth.current(jwt);return KnowledgeBase.suggest(req.text());}
    @GetMapping("/team") public List<AuthController.Profile> team(@AuthenticationPrincipal Jwt jwt) {UserAccount u=auth.current(jwt);return users.findAllByOrderByNameAsc().stream().filter(a->u.getRole()!=UserAccount.Role.EMPLOYEE||a.isActive()&&a.getRole()!=UserAccount.Role.EMPLOYEE).map(AuthController.Profile::of).toList();}
    @PatchMapping("/team/{id}") @Transactional public AuthController.Profile updateUser(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody UserUpdate req) {
        UserAccount me=auth.current(jwt);TicketService.admin(me);UserAccount u=users.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"User not found"));
        if(u.getId().equals(me.getId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"You cannot change your own access");
        if(publicDemo&&u.getEmail().endsWith("@resolvehub.demo")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Sample accounts stay available for visitors. Register a new account to explore role management.");
        u.role=req.role();u.active=req.active();return AuthController.Profile.of(users.save(u));
    }
    @GetMapping("/notifications") public List<Notification> notifications(@AuthenticationPrincipal Jwt jwt) {return notifications.findTop50ByUserIdOrderByCreatedAtDesc(auth.current(jwt).id);}
    @PostMapping("/notifications/read") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional public void markRead(@AuthenticationPrincipal Jwt jwt) {var items=notifications.findTop50ByUserIdOrderByCreatedAtDesc(auth.current(jwt).id);items.forEach(n->n.read=true);notifications.saveAll(items);}
    @GetMapping("/dashboard") public Map<String,Object> dashboard(@AuthenticationPrincipal Jwt jwt) {
        var list=service.visible(auth.current(jwt));Instant now=Instant.now();var resolved=list.stream().filter(t->!t.isActive()).toList();
        long overdue=list.stream().filter(t->t.isActive()&&t.dueAt.isBefore(now)).count();
        double avg=resolved.stream().filter(t->t.resolvedAt!=null).mapToLong(t->Duration.between(t.createdAt,t.resolvedAt).toMinutes()).average().orElse(0)/60;
        long compliant=resolved.stream().filter(t->t.resolvedAt!=null&&!t.resolvedAt.isAfter(t.dueAt)).count();
        List<Map<String,Object>> trend=new ArrayList<>();for(int i=6;i>=0;i--) {LocalDate day=LocalDate.now(ZoneOffset.UTC).minusDays(i);trend.add(Map.of("date",day,"created",list.stream().filter(t->t.createdAt.atZone(ZoneOffset.UTC).toLocalDate().equals(day)).count(),"resolved",list.stream().filter(t->t.resolvedAt!=null&&t.resolvedAt.atZone(ZoneOffset.UTC).toLocalDate().equals(day)).count()));}
        Map<String,Long> categories=new LinkedHashMap<>();for(var c:Ticket.Category.values())categories.put(c.name(),list.stream().filter(t->t.category==c).count());
        return Map.of("total",list.size(),"open",list.stream().filter(Ticket::isActive).count(),"resolved",resolved.size(),"overdue",overdue,"unassigned",list.stream().filter(t->t.isActive()&&t.assigneeId==null).count(),"averageResolutionHours",Math.round(avg*10)/10.0,"slaCompliance",resolved.isEmpty()?100:Math.round(compliant*100.0/resolved.size()),"trend",trend,"categories",categories);
    }
    @GetMapping(value="/reports/tickets.csv",produces="text/csv") public ResponseEntity<String> export(@AuthenticationPrincipal Jwt jwt) {
        var u=auth.current(jwt);TicketService.staff(u);StringBuilder csv=new StringBuilder("Reference,Title,Status,Priority,Category,Department,Created,Due,Resolved\r\n");
        for(Ticket t:service.visible(u)) csv.append(String.join(",",List.of("RH-"+t.id,t.title,t.status.name(),t.priority.name(),t.category.name(),t.department,t.createdAt.toString(),t.dueAt.toString(),t.resolvedAt==null?"":t.resolvedAt.toString()).stream().map(ApiController::csv).toList())).append("\r\n");
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=resolvehub-tickets.csv").body(csv.toString());
    }
    private static String csv(String value) {String safe=value.matches("^[=+@\\-\\t\\r].*")?"'"+value:value;return "\""+safe.replace("\"","\"\"")+"\"";}
}
