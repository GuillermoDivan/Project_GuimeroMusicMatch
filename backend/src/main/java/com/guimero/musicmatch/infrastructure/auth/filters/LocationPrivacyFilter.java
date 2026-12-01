package com.guimero.musicmatch.infrastructure.auth.filters;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.core.annotation.Order;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/** Incluso los rechazos previos a MVC (401/403/JSON) quedan fuera de caché. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class LocationPrivacyFilter extends OncePerRequestFilter {
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getRequestURI().matches("/users/[0-9]+/location")) response.setHeader("Cache-Control", "no-store");
        chain.doFilter(request, response);
    }
}
