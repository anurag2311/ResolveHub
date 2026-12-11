package com.resolvehub;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;

@RestController @RequestMapping("/api/auth")
public class AuthController {
    @Value("${resolvehub.demo}") private boolean demo;
    @Value("${resolvehub.public-demo}") private boolean publicDemo;
    private final UserRepository users; private final PasswordEncoder passwords; private final JwtEncoder encoder;
    public AuthController(UserRepository users,PasswordEncoder passwords,JwtEncoder encoder) { this.users=users;this.passwords=passwords;this.encoder=encoder; }
    record Login(@Email @NotBlank String email,@NotBlank @Size(max=100) String password) {}
    @GetMapping("/config") public Map<String,Boolean> config() {return Map.of("demo",demo,"publicDemo",publicDemo);}
    record Register(@NotBlank @Size(max=80) String name,@Email @NotBlank @Size(max=160) String email,@Size(min=10,max=100) @NotBlank String password,@NotBlank @Size(max=80) String department) {}
    public record Profile(Long id,String name,String email,UserAccount.Role role,String department,boolean active) {
        public static Profile of(UserAccount u) { return new Profile(u.getId(),u.getName(),u.getEmail(),u.getRole(),u.getDepartment(),u.isActive()); }
    }
    @PostMapping("/login") public Map<String,Object> login(@Valid @RequestBody Login req) {
        var user=users.findByEmailIgnoreCase(req.email().trim()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid email or password"));
        if(!passwords.matches(req.password(),user.getPasswordHash())||!user.isActive()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid email or password");
        return token(user);
    }
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> register(@Valid @RequestBody Register req) {
        if(users.findByEmailIgnoreCase(req.email().trim()).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT,"An account with this email already exists");
        var u=new UserAccount(); u.name=req.name().trim();u.email=req.email().trim().toLowerCase(Locale.ROOT);u.passwordHash=passwords.encode(req.password());u.department=req.department().trim();
        return token(users.save(u));
    }
    @GetMapping("/me") public Profile me(@AuthenticationPrincipal Jwt jwt) { return Profile.of(current(jwt)); }
    public UserAccount current(Jwt jwt) {
        if(jwt==null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Please sign in");
        return users.findById(Long.valueOf(jwt.getSubject())).filter(u->u.isActive()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Account unavailable"));
    }
    private Map<String,Object> token(UserAccount user) {
        Instant now=Instant.now();
        var claims=JwtClaimsSet.builder().issuer("resolvehub").subject(user.getId().toString()).issuedAt(now).expiresAt(now.plusSeconds(28800)).claim("role",user.getRole().name()).build();
        String token=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
        return Map.of("token",token,"user",Profile.of(user),"expiresAt",now.plusSeconds(28800));
    }
}
