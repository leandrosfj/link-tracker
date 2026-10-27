package dev.linktracker.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration
public class SecurityConfig {
  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(12);
  }

  @Bean
  JwtEncoder jwtEncoder(AppProperties p) {
    return new NimbusJwtEncoder(
        new ImmutableSecret<>(p.jwtSecret().getBytes(StandardCharsets.UTF_8)));
  }

  @Bean
  JwtDecoder jwtDecoder(AppProperties p) {
    var decoder =
        NimbusJwtDecoder.withSecretKey(
                new SecretKeySpec(p.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            new JwtTimestampValidator(java.time.Duration.ZERO),
            new JwtIssuerValidator("link-tracker"),
            new JwtClaimValidator<List<String>>(
                "aud", v -> v != null && v.contains("link-tracker-admin"))));
    return decoder;
  }

  @Bean
  CookieCsrfTokenRepository csrfTokenRepository(AppProperties p) {
    var csrf = new CookieCsrfTokenRepository();
    csrf.setCookieCustomizer(
        c -> c.httpOnly(true).secure(p.secureCookies()).sameSite("Lax").path("/"));
    return csrf;
  }

  @Bean
  SecurityFilterChain filterChain(
      HttpSecurity http,
      AppProperties p,
      MeterRegistry meters,
      JwtDecoder decoder,
      CookieCsrfTokenRepository csrf)
      throws Exception {
    var jwtProvider =
        new org.springframework.security.oauth2.server.resource.authentication
            .JwtAuthenticationProvider(decoder);
    var bearer =
        new org.springframework.security.oauth2.server.resource.web.authentication
            .BearerTokenAuthenticationFilter(
            new org.springframework.security.authentication.ProviderManager(jwtProvider));
    bearer.setBearerTokenResolver(
        request -> {
          String path =
              org.springframework.web.util.UrlPathHelper.defaultInstance.getPathWithinApplication(
                  request);
          boolean protectedPath =
              (path.startsWith("/api/") && !path.equals("/api/auth/login"))
                  || path.equals("/app")
                  || (path.startsWith("/actuator")
                      && !path.equals("/actuator/health")
                      && !path.startsWith("/actuator/health/"));
          if (!protectedPath) return null;
          if (request.getCookies() != null)
            for (Cookie c : request.getCookies())
              if (c.getName().equals("lt_access")) return c.getValue();
          return null;
        });
    bearer.setAuthenticationEntryPoint(
        (request, response, error) -> {
          if (request.getRequestURI().equals("/app")) {
            response.sendRedirect("/login?expired=1");
            return;
          }
          response.setStatus(401);
          response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
          response
              .getWriter()
              .write(
                  "{\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"Please sign in again.\"}");
        });
    http.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // Cookie JWT is reauthenticated per request; only login/logout rotate CSRF.
        .csrf(
            c ->
                c.csrfTokenRepository(csrf)
                    .sessionAuthenticationStrategy(
                        new org.springframework.security.web.authentication.session
                            .NullAuthenticatedSessionStrategy()))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        "/",
                        "/login",
                        "/api/auth/login",
                        "/assets/**",
                        "/actuator/health",
                        "/actuator/health/**",
                        "/error")
                    .permitAll()
                    .requestMatchers("/actuator", "/actuator/**")
                    .authenticated()
                    .requestMatchers(
                        org.springframework.http.HttpMethod.GET, "/{code:[A-Za-z0-9]{8}}")
                    .permitAll()
                    .requestMatchers(
                        org.springframework.http.HttpMethod.HEAD, "/{code:[A-Za-z0-9]{8}}")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(
                        (request, response, error) -> {
                          if (request.getRequestURI().equals("/app")) {
                            response.sendRedirect("/login");
                            return;
                          }
                          response.setStatus(401);
                          response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                          response
                              .getWriter()
                              .write(
                                  "{\"type\":\"about:blank\",\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"Please sign in.\"}");
                        })
                    .accessDeniedHandler(
                        (request, response, error) -> {
                          response.setStatus(403);
                          response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                          response
                              .getWriter()
                              .write(
                                  "{\"type\":\"about:blank\",\"title\":\"Forbidden\",\"status\":403,\"detail\":\"Request rejected. Reload the page and try again.\"}");
                        }))
        .headers(
            h ->
                h.contentSecurityPolicy(
                    c ->
                        c.policyDirectives(
                            "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'")))
        .requestCache(c -> c.disable())
        .formLogin(c -> c.disable())
        .httpBasic(c -> c.disable())
        .logout(c -> c.disable())
        .addFilterBefore(bearer, UsernamePasswordAuthenticationFilter.class)
        .addFilterBefore(
            new RateLimitFilter(p, meters), UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }
}
