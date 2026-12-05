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
 * Refuses every change asked for from a screen shown as of a date (it sends its as-of date in the X-As-Of header):
 * any API request but a read, and but loading a sheet (which only shows it), is answered 409 with the reason,
 * before anything is written to the store or the audit file.
 */
@Component
public class AsOfGuard extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith("/api/")) return true;
        String method = request.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method)) return true;
        // loading a sheet by id: PUT /api/sheets/{sheetId}
        return "PUT".equals(method) && path.matches("/api/sheets/[^/]+/?");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!AsOfView.isSet(request)) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_CONFLICT);
        response.setContentType("text/plain;charset=UTF-8");
        response.getOutputStream().write(("The sheet is shown as of " + request.getHeader(AsOfView.HEADER).trim()
                + ": nothing can be changed until the as-of date is cleared.").getBytes(StandardCharsets.UTF_8));
    }
}
