package dev.linktracker.config;

import java.util.UUID;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class DemoSeed {
  @Bean
  ApplicationRunner initialize(
      AppProperties p,
      Environment env,
      JdbcClient jdbc,
      PasswordEncoder passwords,
      TransactionTemplate tx) {
    return args -> {
      boolean demo = env.acceptsProfiles(Profiles.of("demo"));
      if (!demo) {
        if (p.jwtSecret().contains("local-demo")
            || !p.secureCookies()
            || !"https".equals(p.publicUrl().getScheme()))
          throw new IllegalStateException(
              "Non-demo mode requires an independent secret, HTTPS and secure cookies.");
        return;
      }
      if (p.demoPassword() == null || p.demoPassword().length() < 12)
        throw new IllegalStateException(
            "Demo mode requires DEMO_PASSWORD with at least 12 characters.");
      UUID workspace = UUID.fromString("11111111-1111-4111-8111-111111111111"),
          user = UUID.fromString("22222222-2222-4222-8222-222222222222");
      tx.executeWithoutResult(
          status -> {
            jdbc.sql(
                    "INSERT INTO workspaces(id,name) VALUES(:id,'Studio Demo') ON CONFLICT(id) DO NOTHING")
                .param("id", workspace)
                .update();
            jdbc.sql(
                    "INSERT INTO users(id,workspace_id,email,password_hash,role) VALUES(:id,:workspace,'admin@example.com',:password,'ADMIN') ON CONFLICT(email) DO NOTHING")
                .param("id", user)
                .param("workspace", workspace)
                .param("password", passwords.encode(p.demoPassword()))
                .update();
            try {
              String seed =
                  new org.springframework.core.io.ClassPathResource("demo/seed.sql")
                      .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
              jdbc.sql(seed).update();
            } catch (java.io.IOException error) {
              throw new IllegalStateException("Demo seed could not be loaded.", error);
            }
          });
    };
  }
}
