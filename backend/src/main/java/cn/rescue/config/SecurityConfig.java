package cn.rescue.config;

import cn.rescue.dao.AuthSessionMapper;
import cn.rescue.dao.UserAccountMapper;
import cn.rescue.model.AuthSession;
import cn.rescue.model.UserAccount;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class SecurityConfig {
  public static String hash(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  @Bean
  BCryptPasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  SecurityFilterChain chain(HttpSecurity http, AuthSessionMapper sessions, UserAccountMapper users)
      throws Exception {
    http.csrf(c -> c.disable())
        .cors(
            c ->
                c.configurationSource(
                    request -> {
                      CorsConfiguration x = new CorsConfiguration();
                      x.setAllowedOriginPatterns(
                          List.of("http://localhost:*", "http://127.0.0.1:*"));
                      x.setAllowedMethods(List.of("GET", "POST", "PUT", "OPTIONS"));
                      x.setAllowedHeaders(List.of("Authorization", "Content-Type"));
                      return x;
                    }))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/api/auth/login", "/api/auth/register", "/api/health")
                    .permitAll()
                    .requestMatchers("/api/admin/**")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated())
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(
                        (q, r, x) -> {
                          r.setStatus(401);
                          r.setContentType("application/json;charset=UTF-8");
                          r.getWriter().write("{\"message\":\"请先登录\"}");
                        })
                    .accessDeniedHandler(
                        (q, r, x) -> {
                          r.setStatus(403);
                          r.setContentType("application/json;charset=UTF-8");
                          r.getWriter().write("{\"message\":\"没有操作权限\"}");
                        }))
        .addFilterBefore(
            new OncePerRequestFilter() {
              protected void doFilterInternal(
                  HttpServletRequest q, HttpServletResponse r, FilterChain c)
                  throws ServletException, IOException {
                String h = q.getHeader("Authorization");
                if (h != null && h.startsWith("Bearer ")) {
                  AuthSession s =
                      sessions.selectOne(
                          new QueryWrapper<AuthSession>().eq("token_hash", hash(h.substring(7))));
                  if (s != null && LocalDateTime.parse(s.expiresAt).isAfter(LocalDateTime.now())) {
                    UserAccount u = users.selectById(s.userId);
                    if (u != null && u.enabled == 1)
                      SecurityContextHolder.getContext()
                          .setAuthentication(
                              new UsernamePasswordAuthenticationToken(
                                  u.id,
                                  null,
                                  List.of(new SimpleGrantedAuthority("ROLE_" + u.role))));
                  }
                }
                c.doFilter(q, r);
              }
            },
            UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }
}
