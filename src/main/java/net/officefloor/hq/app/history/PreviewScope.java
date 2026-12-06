package net.officefloor.hq.app.history;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Applies the screen's preview date (the X-Preview header) to an API read while it is answered, so the sheet's
 * today reads as that date. A change is never previewed: it always uses the sheet's real today.
 */
@Component
public class PreviewScope extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/") || !"GET".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        PreviewView.set(PreviewView.parse(request.getHeader(PreviewView.HEADER)));
        try {
            chain.doFilter(request, response);
        } finally {
            PreviewView.set(null);
        }
    }
}
