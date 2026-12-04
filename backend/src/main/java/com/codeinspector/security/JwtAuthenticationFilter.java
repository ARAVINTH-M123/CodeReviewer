package com.codeinspector.security;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.codeinspector.dto.ApiErrorResponse;
import com.codeinspector.entity.AppUser;
import com.codeinspector.repository.AppUserRepository;
import tools.jackson.databind.ObjectMapper;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Extracts and validates the JWT bearer token on every request. Users whose
 * password change is still pending can only reach the endpoints needed to
 * change the password.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

        private static final Set<String> PATHS_ALLOWED_WITH_PENDING_PASSWORD_CHANGE = Set.of(
                        "/api/auth/me",
                        "/api/auth/change-password",
                        "/api/auth/logout",
                        "/actuator/health");

        private final JwtTokenService jwtTokenService;
        private final AppUserRepository appUserRepository;
        private final ObjectMapper objectMapper;

        public JwtAuthenticationFilter(JwtTokenService jwtTokenService, AppUserRepository appUserRepository,
                        ObjectMapper objectMapper) {
                this.jwtTokenService = jwtTokenService;
                this.appUserRepository = appUserRepository;
                this.objectMapper = objectMapper;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
                        throws ServletException, IOException {

                String header = request.getHeader("Authorization");
                if (header == null || !header.startsWith("Bearer ")) {
                        filterChain.doFilter(request, response);
                        return;
                }

                String token = header.substring(7);
                Claims claims = jwtTokenService.parseToken(token);
                if (claims == null) {
                        filterChain.doFilter(request, response);
                        return;
                }

                Long userId = claims.get("uid", Long.class);
                if (userId == null) {
                        filterChain.doFilter(request, response);
                        return;
                }

                AppUser user = appUserRepository.findById(userId).orElse(null);
                if (user == null || !user.isEnabled()) {
                        filterChain.doFilter(request, response);
                        return;
                }

                if (user.isMustChangePassword()
                                && !PATHS_ALLOWED_WITH_PENDING_PASSWORD_CHANGE.contains(request.getRequestURI())) {
                        writeError(response, HttpStatus.FORBIDDEN,
                                        "Password change required before using the application.");
                        return;
                }

                AppUserPrincipal principal = new AppUserPrincipal(user);
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                principal, null, principal.getAuthorities());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                filterChain.doFilter(request, response);
        }

        private void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
                response.setStatus(status.value());
                response.setContentType("application/json");
                ApiErrorResponse error = new ApiErrorResponse(
                                java.time.Instant.now(), status.value(), status.getReasonPhrase(), message, null, List.of());
                response.getWriter().write(objectMapper.writeValueAsString(error));
        }

        @Override
        protected boolean shouldNotFilter(HttpServletRequest request) {
                // The webhook endpoint is protected by HMAC signature verification instead.
                return request.getRequestURI().startsWith("/api/webhooks/")
                                || request.getRequestURI().equals("/api/github/webhook");
        }
}
