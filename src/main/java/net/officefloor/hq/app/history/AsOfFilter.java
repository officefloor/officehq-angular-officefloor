package net.officefloor.hq.app.history;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses every change made while the as-of date is set: a non-GET API request carrying the
 * {@code asof} parameter is a 400 carrying the reason, and writes nothing. Loading a sheet reads
 * only, so it goes through.
 */
@Component
public class AsOfFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        String asof = request.getParameter(AsOf.PARAM);
        if (path.startsWith("/api/") && !"GET".equalsIgnoreCase(request.getMethod()) && asof != null
                && !asof.isBlank() && !path.endsWith("/load") && !path.startsWith("/api/users/")) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("text/plain;charset=UTF-8");
            response.getOutputStream().write(AsOf.REFUSED.getBytes(StandardCharsets.UTF_8));
            return;
        }
        chain.doFilter(request, response);
    }
}
