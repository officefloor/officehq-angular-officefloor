package net.officefloor.hq.app.preview;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Reads a sheet ({@code GET /api/sheets/...}) with the {@code preview} date its screen asked for,
 *  standing in for the sheet's today in every figure; a change never carries one. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PreviewDateFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        LocalDate preview = "GET".equals(request.getMethod()) && request.getRequestURI().startsWith("/api/sheets/")
                ? PreviewDate.param(request.getParameter("preview"))
                : null;
        PreviewDate.set(preview);
        try {
            chain.doFilter(request, response);
        } finally {
            PreviewDate.set(null);
        }
    }
}
