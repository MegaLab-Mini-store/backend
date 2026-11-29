package kg.megalab.ministorebackend.auth;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

// US-30: если токен не кассирский, пробуем найти его среди токенов клиентов Mini App.
// Не @Component специально: иначе Spring Boot зарегистрирует фильтр второй раз, вне Security.
public class ClientBearerFilter extends OncePerRequestFilter {

    public static final String ROLE_CLIENT = "ROLE_CLIENT";

    private final ClientAuthService clientAuth;

    public ClientBearerFilter(ClientAuthService clientAuth) {
        this.clientAuth = clientAuth;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        boolean alreadyAuthenticated = SecurityContextHolder.getContext().getAuthentication() != null;
        if (!alreadyAuthenticated && header != null && header.startsWith("Bearer ")) {
            clientAuth.clientIdForToken(header.substring(7)).ifPresent(clientId ->
                    SecurityContextHolder.getContext().setAuthentication(
                            new UsernamePasswordAuthenticationToken(new ClientPrincipal(clientId), null,
                                    List.of(new SimpleGrantedAuthority(ROLE_CLIENT)))));
        }
        chain.doFilter(request, response);
    }
}
