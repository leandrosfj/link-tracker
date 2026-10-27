package dev.linktracker.auth;

import dev.linktracker.config.AppProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final AccountRepository accounts;
  private final PasswordEncoder passwords;
  private final JwtEncoder encoder;
  private final AppProperties properties;
  private final String dummy;
  private final org.springframework.security.web.csrf.CsrfTokenRepository csrf;

  public AuthController(
      AccountRepository accounts,
      PasswordEncoder passwords,
      JwtEncoder encoder,
      AppProperties properties,
      org.springframework.security.web.csrf.CsrfTokenRepository csrf) {
    this.accounts = accounts;
    this.passwords = passwords;
    this.encoder = encoder;
    this.properties = properties;
    this.csrf = csrf;
    this.dummy = passwords.encode("unused-local-timing-placeholder");
  }

  public record LoginRequest(
      @NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 128) String password) {}

  public record AccountView(String email, String role) {}

  @PostMapping("/login")
  ResponseEntity<AccountView> login(
      @Valid @RequestBody LoginRequest request,
      jakarta.servlet.http.HttpServletRequest servletRequest,
      jakarta.servlet.http.HttpServletResponse servletResponse) {
    var optional = accounts.byEmail(request.email());
    boolean valid =
        passwords.matches(
            request.password(),
            optional.map(AccountRepository.Account::passwordHash).orElse(dummy));
    if (optional.isEmpty() || !valid)
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
    var account = optional.get();
    Instant now = Instant.now();
    var claims =
        JwtClaimsSet.builder()
            .issuer("link-tracker")
            .audience(List.of("link-tracker-admin"))
            .subject(account.id().toString())
            .issuedAt(now)
            .expiresAt(now.plusSeconds(900))
            .build();
    String token =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    csrf.saveToken(null, servletRequest, servletResponse);
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, cookie(token, 900).toString())
        .body(new AccountView(account.email(), account.role()));
  }

  @PostMapping("/logout")
  ResponseEntity<Void> logout(
      jakarta.servlet.http.HttpServletRequest request,
      jakarta.servlet.http.HttpServletResponse response) {
    csrf.saveToken(null, request, response);
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, cookie("", 0).toString())
        .build();
  }

  @GetMapping("/me")
  AccountView me(@AuthenticationPrincipal Jwt jwt) {
    var a = accounts.require(jwt.getSubject());
    return new AccountView(a.email(), a.role());
  }

  private ResponseCookie cookie(String value, int age) {
    return ResponseCookie.from("lt_access", value)
        .httpOnly(true)
        .secure(properties.secureCookies())
        .sameSite("Lax")
        .path("/")
        .maxAge(age)
        .build();
  }
}
