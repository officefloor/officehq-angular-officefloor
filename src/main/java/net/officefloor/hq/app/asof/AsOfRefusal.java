package net.officefloor.hq.app.asof;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * While a screen shows the sheet as of a date, every change it asks for is refused before it reaches the
 * store (so nothing is written and nothing audited); reading, and loading a sheet, still go through.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AsOfRefusal extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String asOf = request.getParameter(AsOfView.PARAM);
        String path = request.getRequestURI();
        boolean change = !"GET".equalsIgnoreCase(request.getMethod()) && !path.endsWith("/load");
        if (asOf != null && !asOf.isBlank() && path.startsWith("/api/") && (change || AsOfView.date(asOf) == null)) {
            response.setStatus(change ? HttpServletResponse.SC_CONFLICT : HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write(change ? "The sheet is shown as of " + asOf.trim()
                    + ": clear the as-of date to change it." : "The as-of date must be a date (yyyy-mm-dd).");
            return;
        }
        chain.doFilter(request, response);
    }
}
