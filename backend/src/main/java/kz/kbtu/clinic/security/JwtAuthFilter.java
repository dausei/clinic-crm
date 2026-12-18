package kz.kbtu.clinic.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import kz.kbtu.clinic.entity.User;
import kz.kbtu.clinic.repository.UserRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Reads "Authorization: Bearer &lt;jwt&gt;", verifies it, loads the user (must exist and be active)
 * and puts an {@link AuthUser} into the SecurityContext. Bad or missing tokens leave the request
 * anonymous; Spring Security then answers 401 on protected endpoints.
 * Not a @Component on purpose: it is only added to the security chain (see SecurityConfig).
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ERROR_ATTR = "jwt_error";

    private final JwtService jwtService;
    private final UserRepository users;

    public JwtAuthFilter(JwtService jwtService, UserRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            try {
                Long userId = jwtService.verifyAccess(token);
                User u = users.findById(userId).orElse(null);
                if (u == null || !u.isActive()) {
                    request.setAttribute(ERROR_ATTR, "Account is not active");
                } else {
                    AuthUser principal = new AuthUser(u.getId(), u.getClinicId(), u.getRole(), u.getEmail(), u.getFullName());
                    var auth = new UsernamePasswordAuthenticationToken(principal, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (ExpiredJwtException e) {
                request.setAttribute(ERROR_ATTR, "Access token expired");
            } catch (JwtException | IllegalArgumentException e) {
                request.setAttribute(ERROR_ATTR, "Invalid access token");
            }
        }
        chain.doFilter(request, response);
    }
}
