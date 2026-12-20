package com.example.demo;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.*;
import org.springframework.security.web.csrf.*;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;
@Configuration
class SecurityConfiguration {
  @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
  @Bean UserDetailsService users(JdbcTemplate db) {
    return email -> db.query("select email, password_hash from accounts where email = ?", (rs, n) -> User.withUsername(rs.getString("email")).password(rs.getString("password_hash")).roles("CUSTOMER").build(), email).stream().findFirst().orElseThrow(() -> new UsernameNotFoundException("Account not found"));
  }
  @Bean AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder passwords) {
    DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users); provider.setPasswordEncoder(passwords); return new ProviderManager(provider);
  }
  @Bean SecurityContextRepository contexts() { return new HttpSessionSecurityContextRepository(); }
  @Bean CsrfTokenRepository csrfTokens() { return new HttpSessionCsrfTokenRepository(); }
  @Bean SecurityFilterChain security(HttpSecurity http, SecurityContextRepository contexts, CsrfTokenRepository csrf) throws Exception {
    http.authorizeHttpRequests(a -> a.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/shop/products").permitAll().requestMatchers("/", "/index.html", "/app.js", "/style.css", "/vendor/**", "/api/auth/csrf", "/api/auth/register", "/api/auth/login").permitAll().anyRequest().authenticated())
      .securityContext(c -> c.securityContextRepository(contexts))
      .csrf(c -> c.csrfTokenRepository(csrf))
      .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.sendError(401)))
      .logout(l -> l.logoutUrl("/api/auth/logout").logoutSuccessHandler((req, res, auth) -> res.setStatus(204)).invalidateHttpSession(true).deleteCookies("JSESSIONID", "SESSION"))
      .formLogin(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable);
    return http.build();
  }
}
@Configuration
@Profile("redis")
@EnableRedisHttpSession
class RedisSessionConfiguration {}
