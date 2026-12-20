package com.example.demo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/auth")
class AuthController {
  private final JdbcTemplate db;
  private final PasswordEncoder passwords;
  private final AuthenticationManager authenticationManager;
  private final SecurityContextRepository contexts;
  private final CsrfTokenRepository csrf;
  private final ApplicationEventPublisher events;
  AuthController(JdbcTemplate db, PasswordEncoder passwords, AuthenticationManager authenticationManager, SecurityContextRepository contexts, CsrfTokenRepository csrf, ApplicationEventPublisher events) {
    this.db = db; this.passwords = passwords; this.authenticationManager = authenticationManager; this.contexts = contexts; this.csrf = csrf; this.events = events;
  }
  record Credentials(@NotBlank @Email @Size(max=254) String email, @NotBlank @Size(min=12, max=72) String password) {}
  record Login(@NotBlank @Email @Size(max=254) String email, @NotBlank @Size(max=72) String password) {}
  record Account(UUID id, String email) {}
  record Registered(UUID id) {}
  record Message(String message) {}
  private static String normalize(String email) { return email.strip().toLowerCase(Locale.ROOT); }
  @GetMapping("/csrf")
  Map<String, String> csrf(CsrfToken token) { return Map.of("headerName", token.getHeaderName(), "token", token.getToken()); }
  @PostMapping("/register")
  @Transactional
  ResponseEntity<?> register(@Valid @RequestBody Credentials input) {
    if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) return ResponseEntity.badRequest().body(new Message("Password must be at most 72 UTF-8 bytes."));
    UUID id = UUID.randomUUID(); String email = normalize(input.email());
    try { db.update("insert into accounts (id, email, password_hash) values (?, ?, ?)", id, email, passwords.encode(input.password())); }
    catch (DuplicateKeyException ex) { return ResponseEntity.status(HttpStatus.CONFLICT).body(new Message("An account with that email already exists.")); }
    events.publishEvent(new Registered(id));
    return ResponseEntity.status(HttpStatus.CREATED).body(new Account(id, email));
  }
  @PostMapping("/login")
  ResponseEntity<?> login(@Valid @RequestBody Login input, HttpServletRequest request, HttpServletResponse response) {
    try {
      if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) throw new BadCredentialsException("Invalid credentials");
      Authentication auth = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(normalize(input.email()), input.password()));
      if (request.getSession(false) != null) request.changeSessionId();
      SecurityContext context = SecurityContextHolder.createEmptyContext(); context.setAuthentication(auth); SecurityContextHolder.setContext(context);
      contexts.saveContext(context, request, response); csrf.saveToken(null, request, response);
      return ResponseEntity.ok(account(auth.getName()));
    } catch (AuthenticationException ex) { return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new Message("Invalid email or password.")); }
  }
  @GetMapping("/me")
  Account me(Authentication auth) { return account(auth.getName()); }
  private Account account(String email) { return db.queryForObject("select id, email from accounts where email = ?", (rs, row) -> new Account(rs.getObject("id", UUID.class), rs.getString("email")), email); }
  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<Message> invalid() { return ResponseEntity.badRequest().body(new Message("Enter a valid email and password.")); }
}
