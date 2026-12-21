package com.eims.api.security;

import com.eims.api.entity.HrUser;
import com.eims.api.repository.HrUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final HrUserRepository userRepository;

    public JwtAuthFilter(JwtService jwtService, HrUserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            try {
                JwtService.Claims claims = jwtService.verify(token);
                HrUser user = userRepository.findById(claims.username()).orElse(null);
                if (user != null && user.isActive()
                        && user.getRole().equals(claims.role())
                        && Objects.equals(user.getEmployeeId(), claims.employeeId())) {
                    UserPrincipal principal = new UserPrincipal(
                            user.getUsername(), user.getRole(), user.getEmployeeId(),
                            user.isActive(), user.isMustChangePassword());
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (Exception ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
