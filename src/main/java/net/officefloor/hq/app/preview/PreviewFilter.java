package net.officefloor.hq.app.preview;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.history.AsOf;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Answers a read (a GET API request) carrying the {@code preview} parameter as if the sheet's today were
 * that date. A change is never previewed: it always uses the sheet's real today. An as-of date, when also
 * given, takes precedence (it stands in for today itself).
 */
@Component
public class PreviewFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        LocalDate date = null;
        String preview = request.getParameter(Preview.PARAM);
        String asof = request.getParameter(AsOf.PARAM);
        if (request.getRequestURI().startsWith("/api/") && "GET".equalsIgnoreCase(request.getMethod())
                && preview != null && !preview.isBlank() && (asof == null || asof.isBlank())) {
            try {
                date = LocalDate.parse(preview.trim());
            } catch (DateTimeParseException e) {
                date = null;
            }
        }
        Preview.set(date);
        try {
            chain.doFilter(request, response);
        } finally {
            Preview.set(null);
        }
    }
}
