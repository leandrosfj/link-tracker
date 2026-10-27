package dev.linktracker.auth;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class AccountRepository {
  private final JdbcClient jdbc;

  public AccountRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public record Account(
      UUID id, UUID workspaceId, String email, String passwordHash, String role) {}

  public Optional<Account> byEmail(String email) {
    return jdbc.sql(
            "SELECT id, workspace_id, email, password_hash, role FROM users WHERE email = :email")
        .param("email", email.trim().toLowerCase(Locale.ROOT))
        .query(Account.class)
        .optional();
  }

  public Account require(String subject) {
    try {
      return jdbc.sql(
              "SELECT id, workspace_id, email, password_hash, role FROM users WHERE id = :id")
          .param("id", UUID.fromString(subject))
          .query(Account.class)
          .optional()
          .orElseThrow(
              () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in again."));
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in again.");
    }
  }
}
