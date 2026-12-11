package com.resolvehub;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service @Transactional
public class TicketService {
    private final TicketRepository tickets; private final UserRepository users; private final EventRepository events; private final NotificationService notifications;
    public TicketService(TicketRepository tickets,UserRepository users,EventRepository events,NotificationService notifications) { this.tickets=tickets;this.users=users;this.events=events;this.notifications=notifications; }
    public static void staff(UserAccount u) { if(u.getRole()==UserAccount.Role.EMPLOYEE) throw new ResponseStatusException(FORBIDDEN,"Support access is required"); }
    public static void admin(UserAccount u) { if(u.getRole()!=UserAccount.Role.ADMIN) throw new ResponseStatusException(FORBIDDEN,"Administrator access is required"); }
    @Transactional(readOnly=true) public List<Ticket> visible(UserAccount u) { return tickets.findAllByOrderByUpdatedAtDesc().stream().filter(t->u.getRole()!=UserAccount.Role.EMPLOYEE||t.requesterId.equals(u.getId())).toList(); }
    @Transactional(readOnly=true) public Ticket get(Long id,UserAccount u) {
        Ticket t=tickets.findById(id).orElseThrow(()->new ResponseStatusException(NOT_FOUND,"Ticket not found"));
        if(u.getRole()==UserAccount.Role.EMPLOYEE&&!t.requesterId.equals(u.getId())) throw new ResponseStatusException(FORBIDDEN,"You can only access your own tickets");
        return t;
    }
    public Ticket create(ApiController.CreateTicket req,UserAccount u) {
        Ticket t=new Ticket();t.title=req.title().trim();t.description=req.description().trim();t.category=req.category();t.priority=req.priority();t.requesterId=u.getId();t.department=u.getDepartment();
        t.dueAt=t.createdAt.plus(Duration.ofHours(Ticket.slaHours(t.priority)));tickets.save(t);
        events.save(new TicketEvent(t,u,"CREATED","Created this ticket"));notifications.send(u.getId(),t.id,"Your ticket RH-"+t.id+" has been received.");return t;
    }
    public Ticket update(Long id,ApiController.UpdateTicket req,UserAccount u) {
        staff(u);Ticket t=get(id,u);
        if(req.version()==null||!req.version().equals(t.version)) throw new ResponseStatusException(CONFLICT,"This ticket was updated. Refresh before saving.");
        if(req.status()==Ticket.Status.RESOLVED||req.status()==Ticket.Status.CLOSED) {
            if(req.resolution()==null||req.resolution().isBlank()) throw new ResponseStatusException(BAD_REQUEST,"Add a resolution before resolving or closing a ticket");
        }
        if(req.status()==Ticket.Status.CLOSED && t.status!=Ticket.Status.RESOLVED && t.status!=Ticket.Status.CLOSED) throw new ResponseStatusException(BAD_REQUEST,"Resolve this ticket before closing it");
        List<String> changes=new ArrayList<>();
        if(req.assigneeId()!=null) {
            UserAccount assignee=users.findById(req.assigneeId()).filter(a->a.isActive()&&a.getRole()!=UserAccount.Role.EMPLOYEE).orElseThrow(()->new ResponseStatusException(BAD_REQUEST,"Choose an active support engineer or admin"));
            if(!Objects.equals(t.assigneeId,assignee.getId())) {t.assigneeId=assignee.getId();changes.add("Assigned to "+assignee.getName()); notifications.send(assignee.getId(),t.id,"You were assigned RH-"+t.id+": "+t.title);}
        } else if(t.assigneeId!=null) {t.assigneeId=null;changes.add("Removed assignment");}
        if(t.priority!=req.priority()) {t.priority=req.priority();t.dueAt=t.createdAt.plus(Duration.ofHours(Ticket.slaHours(t.priority)));changes.add("Priority set to "+t.priority);}
        if(t.status!=req.status()) {
            changes.add("Status changed from "+t.status+" to "+req.status());t.status=req.status();
            t.resolvedAt=t.isActive()?null:Instant.now();
        }
        String resolution=req.resolution()==null?null:req.resolution().trim();
        if(!Objects.equals(resolution,t.resolution)) {t.resolution=resolution;changes.add("Updated resolution notes");}
        if(!changes.isEmpty()) {t.updatedAt=Instant.now();events.save(new TicketEvent(t,u,"UPDATED",String.join(" · ",changes)));notifications.send(t.requesterId,t.id,"RH-"+t.id+": "+String.join(" · ",changes));}
        return tickets.saveAndFlush(t);
    }
    public Ticket reopen(Long id,UserAccount u) {
        Ticket t=get(id,u);if(t.isActive()) throw new ResponseStatusException(BAD_REQUEST,"This ticket is already active");
        t.status=Ticket.Status.OPEN;t.resolvedAt=null;t.escalated=false;t.dueAt=Instant.now().plus(Duration.ofHours(Ticket.slaHours(t.priority)));t.updatedAt=Instant.now();
        events.save(new TicketEvent(t,u,"REOPENED","Reopened this ticket"));
        notifications.send(t.assigneeId==null?t.requesterId:t.assigneeId,t.id,"RH-"+t.id+" was reopened.");return tickets.saveAndFlush(t);
    }
    public TicketEvent comment(Long id,String message,UserAccount u) {Ticket t=get(id,u);t.updatedAt=Instant.now();TicketEvent e=events.save(new TicketEvent(t,u,"COMMENT",message.trim()));Long recipient=u.getId().equals(t.requesterId)?t.assigneeId:t.requesterId;if(recipient!=null&&!recipient.equals(u.getId())) notifications.send(recipient,t.id,u.getName()+" commented on RH-"+t.id);return e;}
    public List<TicketEvent> history(Long id,UserAccount u) {get(id,u);return events.findByTicketIdOrderByCreatedAtAsc(id);}
    public Map<String,Object> view(Ticket t) {
        Map<String,Object> m=new LinkedHashMap<>();m.put("id",t.id);m.put("version",t.version);m.put("reference",String.format("RH-%04d",t.id));m.put("title",t.title);m.put("description",t.description);m.put("status",t.status);m.put("priority",t.priority);m.put("category",t.category);m.put("requesterId",t.requesterId);m.put("requester",users.findById(t.requesterId).map(a->a.getName()).orElse("Former user"));m.put("assigneeId",t.assigneeId);m.put("assignee",t.assigneeId==null?null:users.findById(t.assigneeId).map(a->a.getName()).orElse("Former user"));m.put("department",t.department);m.put("createdAt",t.createdAt);m.put("updatedAt",t.updatedAt);m.put("dueAt",t.dueAt);m.put("resolvedAt",t.resolvedAt);m.put("resolution",t.resolution);m.put("escalated",t.escalated);m.put("overdue",t.isActive()&&t.dueAt.isBefore(Instant.now()));return m;
    }
}
