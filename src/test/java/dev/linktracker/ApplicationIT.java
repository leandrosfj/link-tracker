package dev.linktracker;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;

@SpringBootTest(
    properties = {
      "app.jwt-secret=test-only-secret-at-least-thirty-two-bytes-long",
      "app.demo-password=DemoLink2026!",
      "app.login-limit=100",
      "app.redirect-limit=10000"
    })
@org.springframework.context.annotation.Import(ApplicationIT.Containers.class)
@AutoConfigureMockMvc(
    print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE)
@ActiveProfiles("demo")
@org.springframework.test.annotation.DirtiesContext(
    classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ApplicationIT {
  @org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
  static class Containers {
    @org.springframework.context.annotation.Bean
    @org.springframework.boot.testcontainers.service.connection.ServiceConnection
    org.testcontainers.containers.PostgreSQLContainer<?> postgres() {
      return new org.testcontainers.containers.PostgreSQLContainer<>("postgres:16-alpine");
    }

    @org.springframework.context.annotation.Bean
    @org.springframework.boot.testcontainers.service.connection.ServiceConnection(name = "redis")
    GenericContainer<?> redis() {
      return new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);
    }
  }

  @Autowired GenericContainer<?> redis;

  @Autowired MockMvc mvc;

  Cookie login() throws Exception {
    var result =
        mvc.perform(
                post("/api/auth/login")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"admin@example.com\",\"password\":\"DemoLink2026!\"}"))
            .andExpect(status().isOk())
            .andReturn();
    return result.getResponse().getCookie("lt_access");
  }

  @Test
  @Order(1)
  void requiresLoginAndCsrfForAdministrativeMutations() throws Exception {
    mvc.perform(get("/api/links")).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/links").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @Order(2)
  void loginIssuesHttpOnlyCookieAndLogoutClearsIt() throws Exception {
    Cookie cookie = login();
    assertThat(cookie).isNotNull();
    assertThat(cookie.isHttpOnly()).isTrue();
    assertThat(cookie.getSecure()).isFalse();
    assertThat(cookie.getMaxAge()).isEqualTo(900);
    assertThat(cookie.getAttribute("SameSite")).isEqualTo("Lax");
    mvc.perform(get("/api/auth/me").cookie(cookie))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("admin@example.com"));
    mvc.perform(post("/api/auth/logout").cookie(cookie)).andExpect(status().isForbidden());
    mvc.perform(post("/api/auth/logout").cookie(cookie).with(csrf()))
        .andExpect(status().isNoContent())
        .andExpect(cookie().maxAge("lt_access", 0));
  }

  @Test
  @Order(3)
  void rejectsInvalidCredentialsAndTamperedCookies() throws Exception {
    mvc.perform(
            post("/api/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@example.com\",\"password\":\"incorrect\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.status").value(401));
    mvc.perform(get("/api/auth/me").cookie(new Cookie("lt_access", "forged")))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @Order(4)
  void loginPageProvidesCsrfAndHealthDoesNotExposeDetails() throws Exception {
    mvc.perform(get("/login"))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components").doesNotExist());
    mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
  }

  @Autowired com.fasterxml.jackson.databind.ObjectMapper json;
  @Autowired org.springframework.jdbc.core.simple.JdbcClient jdbc;

  String createLink(Cookie cookie, String name) throws Exception {
    return mvc.perform(
            post("/api/links")
                .cookie(cookie)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\""
                        + name
                        + "\",\"destinationUrl\":\"https://example.com/products?item=1#details\",\"utmSource\":\"email\",\"utmMedium\":\"newsletter\",\"utmCampaign\":\"autumn launch\"}"))
        .andExpect(status().isCreated())
        .andReturn()
        .getResponse()
        .getContentAsString();
  }

  @Test
  @Order(10)
  void createsListsResolvesAndDeactivatesLink() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "Autumn launch"));
    String id = link.get("id").asText(), code = link.get("code").asText();
    assertThat(link.get("shortUrl").asText()).isEqualTo("http://localhost:8080/" + code);
    mvc.perform(get("/api/links").cookie(cookie))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    mvc.perform(get("/" + code))
        .andExpect(status().isFound())
        .andExpect(
            header()
                .string(
                    "Location",
                    "https://example.com/products?item=1&utm_source=email&utm_medium=newsletter&utm_campaign=autumn%20launch#details"))
        .andExpect(header().string("Cache-Control", "no-store"));
    mvc.perform(
            patch("/api/links/" + id)
                .cookie(cookie)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.active").value(false));
    org.awaitility.Awaitility.await()
        .atMost(java.time.Duration.ofSeconds(7))
        .untilAsserted(() -> mvc.perform(get("/" + code)).andExpect(status().isGone()));
    assertThat(
            jdbc.sql("SELECT count(*) FROM audit_log WHERE link_id=:id")
                .param("id", java.util.UUID.fromString(id))
                .query(Long.class)
                .single())
        .isEqualTo(2);
  }

  @Test
  @Order(11)
  void rejectsInvalidInputUnknownFieldsAndUnsupportedMutations() throws Exception {
    Cookie cookie = login();
    mvc.perform(
            post("/api/links")
                .cookie(cookie)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"x\",\"destinationUrl\":\"https://example.com.evil.test\",\"utmSource\":\"email\",\"utmMedium\":\"newsletter\",\"utmCampaign\":\"launch\"}"))
        .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/links")
                .cookie(cookie)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"workspaceId\":\"11111111-1111-4111-8111-111111111111\"}"))
        .andExpect(status().isBadRequest());
    var link = json.readTree(createLink(cookie, "Mutation test"));
    mvc.perform(
            patch("/api/links/" + link.get("id").asText())
                .cookie(cookie)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":true}"))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/links?size=1000").cookie(cookie)).andExpect(status().isBadRequest());
    mvc.perform(get("/api/links?page=-1").cookie(cookie)).andExpect(status().isBadRequest());
  }

  @Test
  @Order(12)
  void hidesForeignWorkspaceLinks() throws Exception {
    var workspace = java.util.UUID.randomUUID();
    var linkId = java.util.UUID.randomUUID();
    jdbc.sql("INSERT INTO workspaces(id,name) VALUES(:id,'Other synthetic workspace')")
        .param("id", workspace)
        .update();
    jdbc.sql(
            "INSERT INTO links(id,workspace_id,code,name,destination_url,utm_source,utm_medium,utm_campaign) VALUES(:id,:workspace,'Foreign1','Private demo link','https://example.com/','test','test','test')")
        .param("id", linkId)
        .param("workspace", workspace)
        .update();
    Cookie cookie = login();
    mvc.perform(
            patch("/api/links/" + linkId)
                .cookie(cookie)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
        .andExpect(status().isNotFound());
    mvc.perform(get("/api/links").cookie(cookie))
        .andExpect(
            content()
                .string(
                    org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Private demo link"))));
  }

  @Test
  @Order(13)
  void expiredAndUnknownCodesNeverRedirect() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "Expired test"));
    String code = link.get("code").asText();
    jdbc.sql("UPDATE links SET expires_at = now() - interval '1 minute' WHERE id=:id")
        .param("id", java.util.UUID.fromString(link.get("id").asText()))
        .update();
    mvc.perform(get("/" + code)).andExpect(status().isGone());
    mvc.perform(get("/Unknown1")).andExpect(status().isNotFound());
  }

  @Autowired org.springframework.data.redis.core.StringRedisTemplate redisTemplate;

  @Test
  @Order(20)
  void cacheTtlBoundsStalenessEvenWhenMutationBypassesInvalidation() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "Cache TTL test"));
    String code = link.get("code").asText();
    mvc.perform(get("/" + code)).andExpect(status().isFound());
    assertThat(redisTemplate.hasKey("links:" + code)).isTrue();
    assertThat(redisTemplate.getExpire("links:" + code)).isBetween(0L, 5L);
    jdbc.sql("UPDATE links SET active=false WHERE id=:id")
        .param("id", java.util.UUID.fromString(link.get("id").asText()))
        .update();
    org.awaitility.Awaitility.await()
        .atMost(java.time.Duration.ofSeconds(7))
        .untilAsserted(() -> mvc.perform(get("/" + code)).andExpect(status().isGone()));
  }

  @Test
  @Order(21)
  void checksExpiryInsideCachedSnapshot() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "Cached expiry"));
    String code = link.get("code").asText();
    jdbc.sql("UPDATE links SET expires_at = now() + interval '1 second' WHERE id=:id")
        .param("id", java.util.UUID.fromString(link.get("id").asText()))
        .update();
    mvc.perform(get("/" + code)).andExpect(status().isFound());
    assertThat(redisTemplate.hasKey("links:" + code)).isTrue();
    org.awaitility.Awaitility.await()
        .atMost(java.time.Duration.ofSeconds(3))
        .untilAsserted(() -> mvc.perform(get("/" + code)).andExpect(status().isGone()));
  }

  @Test
  @Order(100)
  void redirectsUsingDatabaseWhenRedisIsStopped() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "Cache outage"));
    String code = link.get("code").asText();
    mvc.perform(get("/" + code)).andExpect(status().isFound());
    assertThat(redisTemplate.hasKey("links:" + code)).isTrue();
    redis.getDockerClient().stopContainerCmd(redis.getContainerId()).exec();
    mvc.perform(get("/" + code)).andExpect(status().isFound());
    mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    var uncached = json.readTree(createLink(cookie, "Created during outage"));
    mvc.perform(get("/" + uncached.get("code").asText())).andExpect(status().isFound());
    // Last integration test: leave Redis stopped; Testcontainers owns cleanup.
  }

  @Test
  @Order(30)
  void recordsOnlyGetRedirectsAndReportsZeroFilledDailySeries() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "Analytics test"));
    String code = link.get("code").asText(), id = link.get("id").asText();
    mvc.perform(head("/" + code)).andExpect(status().isFound());
    mvc.perform(get("/" + code)).andExpect(status().isFound());
    mvc.perform(get("/" + code)).andExpect(status().isFound());
    org.awaitility.Awaitility.await()
        .atMost(java.time.Duration.ofSeconds(5))
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.sql("SELECT count(*) FROM click_events WHERE link_id=:id")
                            .param("id", java.util.UUID.fromString(id))
                            .query(Long.class)
                            .single())
                    .isEqualTo(2));
    var today = java.time.LocalDate.now(java.time.ZoneOffset.UTC);
    mvc.perform(
            get("/api/links/" + id + "/stats")
                .cookie(cookie)
                .param("from", today.minusDays(2).toString())
                .param("to", today.plusDays(1).toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(2))
        .andExpect(jsonPath("$.days.length()").value(3))
        .andExpect(jsonPath("$.days[0].clicks").value(0))
        .andExpect(jsonPath("$.days[2].clicks").value(2));
  }

  @Test
  @Order(31)
  void statisticsUseUtcExclusiveEndAndRejectInvalidRanges() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "UTC boundary"));
    var id = java.util.UUID.fromString(link.get("id").asText());
    for (String time :
        java.util.List.of(
            "2026-10-25T23:59:59Z",
            "2026-10-26T00:00:00Z",
            "2026-10-26T23:59:59Z",
            "2026-10-27T00:00:00Z"))
      jdbc.sql("INSERT INTO click_events(event_id,link_id,occurred_at) VALUES(:event,:link,:time)")
          .param("event", java.util.UUID.randomUUID())
          .param("link", id)
          .param("time", java.sql.Timestamp.from(java.time.Instant.parse(time)))
          .update();
    mvc.perform(get("/api/links/" + id + "/stats?from=2026-10-26&to=2026-10-27").cookie(cookie))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(2));
    mvc.perform(get("/api/links/" + id + "/stats?from=2026-10-27&to=2026-10-27").cookie(cookie))
        .andExpect(status().isBadRequest());
    mvc.perform(get("/api/links/" + id + "/stats?from=2026-01-01&to=2026-10-27").cookie(cookie))
        .andExpect(status().isBadRequest());
    var foreign =
        jdbc.sql("SELECT id FROM links WHERE code='Foreign1'").query(java.util.UUID.class).single();
    mvc.perform(
            get("/api/links/" + foreign + "/stats?from=2026-10-26&to=2026-10-27").cookie(cookie))
        .andExpect(status().isNotFound());
  }

  @Test
  @Order(32)
  void invalidAuthenticationCookieDoesNotBreakPublicPagesOrRedirects() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "Public access test"));
    var invalid = new Cookie("lt_access", "expired-or-forged");
    mvc.perform(get("/login").cookie(invalid)).andExpect(status().isOk());
    mvc.perform(get("/" + link.get("code").asText()).cookie(invalid)).andExpect(status().isFound());
    mvc.perform(get("/assets/app.js").cookie(invalid)).andExpect(status().isOk());
  }

  @Autowired dev.linktracker.clicks.ClickStore clickStore;

  @Test
  @Order(33)
  void replayedClickEventIsInsertedOnce() throws Exception {
    Cookie cookie = login();
    var link = json.readTree(createLink(cookie, "Replay test"));
    var id = java.util.UUID.fromString(link.get("id").asText());
    var event =
        new dev.linktracker.clicks.ClickStore.Event(
            java.util.UUID.randomUUID(), id, java.time.Instant.now());
    clickStore.save(java.util.List.of(event));
    clickStore.save(java.util.List.of(event));
    assertThat(
            jdbc.sql("SELECT count(*) FROM click_events WHERE link_id=:id")
                .param("id", id)
                .query(Long.class)
                .single())
        .isEqualTo(1);
    mvc.perform(
            patch("/api/links/" + id)
                .cookie(cookie)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.clicks").value(1));
  }
}
