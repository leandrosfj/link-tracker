package dev.linktracker;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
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
      "app.login-limit=2",
      "app.redirect-limit=10000"
    })
@org.springframework.context.annotation.Import(CsrfFlowIT.Containers.class)
@AutoConfigureMockMvc(
    print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE)
@ActiveProfiles("demo")
@org.springframework.test.annotation.DirtiesContext(
    classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class CsrfFlowIT {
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
  @Autowired com.fasterxml.jackson.databind.ObjectMapper json;

  @Test
  void realBrowserCsrfSurvivesRepeatedAuthenticationAndRotatesAtLoginAndLogout() throws Exception {
    var browser = new BrowserClient();
    String beforeLogin =
        browser.token(browser.perform(get("/login")).getResponse().getContentAsString());
    String originalCookie = browser.cookies.get("XSRF-TOKEN").getValue();
    browser.perform(
        post("/api/auth/login")
            .header("X-XSRF-TOKEN", beforeLogin)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"admin@example.com\",\"password\":\"DemoLink2026!\"}"));
    assertThat(browser.lastStatus).isEqualTo(200);
    assertThat(browser.cookies).doesNotContainKey("XSRF-TOKEN");
    String token = browser.token(browser.perform(get("/app")).getResponse().getContentAsString());
    assertThat(browser.cookies.get("XSRF-TOKEN").getValue()).isNotEqualTo(originalCookie);
    browser.perform(
        post("/api/links")
            .header("X-XSRF-TOKEN", beforeLogin)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}"));
    assertThat(browser.lastStatus).isEqualTo(403);
    assertThat(browser.cookies).containsKey("XSRF-TOKEN");
    browser.perform(get("/api/auth/me"));
    browser.perform(get("/api/links"));
    assertThat(browser.cookies).containsKey("XSRF-TOKEN");
    browser.perform(
        post("/api/links")
            .header("X-XSRF-TOKEN", token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                "{\"name\":\"Real CSRF flow\",\"destinationUrl\":\"https://example.com/products\",\"utmSource\":\"email\",\"utmMedium\":\"newsletter\",\"utmCampaign\":\"csrf-regression\"}"));
    assertThat(browser.lastStatus).isEqualTo(201);
    String id = json.readTree(browser.lastBody).get("id").asText();
    browser.perform(
        patch("/api/links/" + id)
            .header("X-XSRF-TOKEN", token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"active\":false}"));
    assertThat(browser.lastStatus).isEqualTo(200);
    browser.perform(post("/api/auth/logout"));
    assertThat(browser.lastStatus).isEqualTo(403);
    browser.perform(post("/api/auth/logout").header("X-XSRF-TOKEN", token));
    assertThat(browser.lastStatus).isEqualTo(204);
    assertThat(browser.cookies).doesNotContainKeys("lt_access", "XSRF-TOKEN");
  }

  @Test
  void encodedLoginConsumesTheSameRateLimitAsCanonicalLogin() throws Exception {
    var browser = new BrowserClient();
    String token = browser.token(browser.perform(get("/login")).getResponse().getContentAsString());
    for (int i = 0; i < 3; i++) {
      String path = i == 0 ? "/api/auth/login" : "/api/auth/%6cogin";
      browser.perform(
          post(java.net.URI.create(path))
              .with(
                  request -> {
                    request.setRemoteAddr("192.0.2.20");
                    return request;
                  })
              .header("X-XSRF-TOKEN", token)
              .contentType(MediaType.APPLICATION_JSON)
              .content("{\"email\":\"admin@example.com\",\"password\":\"incorrect\"}"));
      assertThat(browser.lastStatus).as("login attempt %s", i).isEqualTo(i < 2 ? 401 : 429);
    }
  }

  class BrowserClient {
    final java.util.Map<String, Cookie> cookies = new java.util.LinkedHashMap<>();
    int lastStatus;
    String lastBody;

    org.springframework.test.web.servlet.MvcResult perform(
        org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
        throws Exception {
      if (!cookies.isEmpty()) request.cookie(cookies.values().toArray(Cookie[]::new));
      var result = mvc.perform(request).andReturn();
      var response = result.getResponse();
      for (Cookie cookie : response.getCookies()) {
        if (cookie.getMaxAge() == 0) cookies.remove(cookie.getName());
        else cookies.put(cookie.getName(), cookie);
      }
      lastStatus = response.getStatus();
      lastBody = response.getContentAsString();
      return result;
    }

    String token(String html) {
      var matcher =
          java.util.regex.Pattern.compile("<meta name=\"_csrf\" content=\"([^\"]+)\"")
              .matcher(html);
      assertThat(matcher.find()).as("HTML contains a rendered CSRF token").isTrue();
      return matcher.group(1);
    }
  }
}
