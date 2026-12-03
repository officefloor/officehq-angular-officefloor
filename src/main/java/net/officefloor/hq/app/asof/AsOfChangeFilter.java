package net.officefloor.hq.app.asof;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Every change to a sheet (any request but a read, under /api/sheets/{sheetId}): refused, writing nothing,
 * while the screen it comes from shows the sheet as of a date; otherwise the sheet's history is kept
 * before the change is made, so the sheet can later be shown as it stood.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AsOfChangeFilter extends OncePerRequestFilter {

    private static final String PREFIX = "/api/sheets/";

    private final AsOfHistory history;

    public AsOfChangeFilter(AsOfHistory history) {
        this.history = history;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        return "GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method)
                || sheetId(request) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String asOf = request.getHeader(AsOfHistory.HEADER);
        if (asOf != null && !asOf.isBlank()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"error\":\"The sheet is shown as of " + json(asOf.trim())
                    + ": clear the as-of date to change anything.\"}");
            return;
        }
        String sheet = sheetId(request);
        if (sheet != null && !sheet.isEmpty() && sheet.length() <= 200) {
            history.beforeChange(sheet);
        }
        chain.doFilter(request, response);
    }

    private static String sheetId(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith(PREFIX)) return null;
        String rest = path.substring(PREFIX.length());
        int slash = rest.indexOf('/');
        String raw = slash < 0 ? rest : rest.substring(0, slash);
        try {
            return URLDecoder.decode(raw.replace("+", "%2B"), StandardCharsets.UTF_8).trim();
        } catch (IllegalArgumentException e) {
            return raw.trim();
        }
    }

    private static String json(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 0x20) b.append(' ');
            else b.append(c);
        }
        return b.toString();
    }
}
