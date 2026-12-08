package com.factory.andon.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, LoginThrottle throttle, SessionRegistry sessionRegistry) throws Exception {
        http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/login", "/lang", "/style.css", "/app.js", "/favicon.svg", "/error").permitAll()
                .requestMatchers("/admin/records/new", "/admin/records/*/edit").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/admin", "/admin/devices", "/admin/devices/*", "/admin/qr/png").hasAnyRole("ADMIN", "VIEWER")
                .requestMatchers(HttpMethod.GET, "/admin/export/records", "/admin/export/devices", "/admin/export/qr").hasAnyRole("ADMIN", "VIEWER")
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/form").hasAnyRole("ADMIN", "USER")
                .requestMatchers("/technicians/suggest").hasAnyRole("ADMIN", "USER")
                .anyRequest().authenticated())
            .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/", false))
            .logout(l -> l.logoutSuccessUrl("/login?logout"))
            .sessionManagement(sm -> sm.maximumSessions(-1).sessionRegistry(sessionRegistry).expiredUrl("/login?expired"))
            .headers(h -> h
                .contentSecurityPolicy(c -> c.policyDirectives(
                    "default-src 'self'; script-src 'self'; style-src 'self'; frame-ancestors 'none'; form-action 'self'"))
                .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
            .addFilterBefore(new LoginThrottleFilter(throttle), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    SessionRegistry sessionRegistry() { return new SessionRegistryImpl(); }

    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() { return new HttpSessionEventPublisher(); }

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
}
