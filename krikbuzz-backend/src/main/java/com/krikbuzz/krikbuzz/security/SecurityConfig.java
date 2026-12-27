package com.krikbuzz.krikbuzz.security;

import com.krikbuzz.krikbuzz.enums.Role;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationEntryPoint entryPoint,
            JwtAccessDeniedHandler deniedHandler,
            JwtAuthenticationConverter roleConverter) {
        return http
                // Authentication uses an explicit Bearer header, never a browser session cookie.
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Public match data is read-only. STOMP still authenticates CONNECT.
                        .requestMatchers(HttpMethod.GET, "/ws").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/health", "/api/matches", "/api/matches/*/balls", "/api/matches/*/deliveries", "/api/matches/*/commentary",
                                "/api/matches/*/leaderboard", "/api/matches/*/chat", "/predictions.html", "/predictions.js", "/chat.js").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/matches/*/predictions/me").hasRole(Role.FAN.name())
                        .requestMatchers(HttpMethod.POST, "/api/matches/*/predictions", "/api/matches/*/chat").hasRole(Role.FAN.name())
                        .requestMatchers(HttpMethod.POST, "/api/matches/*/simulate").hasRole(Role.ADMIN.name())
                        .requestMatchers(HttpMethod.POST, "/api/matches/*/ask", "/api/auth/signup", "/api/auth/login").permitAll()
                        .requestMatchers("/api/admin/**").hasRole(Role.ADMIN.name())
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter)))
                .build();
    }

    @Bean
    public JwtAuthenticationConverter roleConverter() {
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("role");
        roles.setAuthorityPrefix("ROLE_");
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }
}
