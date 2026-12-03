package kg.megalab.ministorebackend.auth;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod; // US-28
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken; // US-30
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision; // US-30
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication; // US-30
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, AuthService auth,
                                    ClientAuthService clientAuth) throws Exception { // US-30: clientAuth
        return http.csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/auth/login", "/actuator/health", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/v1/auth/telegram").permitAll() // US-30: вход клиента Mini App
                        .requestMatchers("/api/v1/clients/me", "/api/v1/clients/me/**").hasAuthority(ClientBearerFilter.ROLE_CLIENT) // US-30
                        .requestMatchers(HttpMethod.GET, "/api/v1/loyalty/settings").authenticated() // US-28: правила бонусов читают и кассир, и клиент
                        .anyRequest().access((authentication, context) -> // US-30: всё остальное - только кассир, не клиент
                                new AuthorizationDecision(isStaff(authentication.get()))))
                .addFilterBefore(new BearerFilter(auth), UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new ClientBearerFilter(clientAuth), BearerFilter.class) // US-30
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint((request, response, error) ->
                        response.sendError(HttpStatus.UNAUTHORIZED.value(), "Требуется вход")))
                .build();
    }

    // US-30: кассир = вошёл (не аноним) и не клиент Mini App
    private static boolean isStaff(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .noneMatch(a -> ClientBearerFilter.ROLE_CLIENT.equals(a.getAuthority()));
    }

    private static final class BearerFilter extends OncePerRequestFilter {
        private final AuthService auth;

        private BearerFilter(AuthService auth) { this.auth = auth; }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                auth.userForToken(header.substring(7)).ifPresent(user ->
                        SecurityContextHolder.getContext().setAuthentication(
                                new UsernamePasswordAuthenticationToken(user, null, List.of())));
            }
            chain.doFilter(request, response);
        }
    }
}
