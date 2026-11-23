package net.officefloor.hq.app;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * A viewer sees everything and changes nothing: every change to a sheet (any non-GET request under
 * {@code /api/sheets/<id>/...}) by a user whose role on that sheet is viewer is refused with HTTP 400
 * before any step runs, so nothing is written and no audit line is recorded. Loading the sheet itself
 * ({@code PUT /api/sheets/<id>}) is a read and passes. The bulk actions pass too: they go through with
 * nothing done, each selected item counted as refused, because a viewer's role allows no action.
 */
@Configuration
public class ViewerGuard {

    private static final Pattern SHEET_PATH = Pattern.compile("^/api/sheets/([^/]+)(/.*)?$");

    /** Bulk actions a viewer may press: they answer with 0 done and every item refused. */
    private static final Set<String> BULK = Set.of("/claims/bulk-open", "/claims/bulk-settle");

    @Bean
    public FilterRegistrationBean<OncePerRequestFilter> viewerGuardFilter(SheetRoleRepository roles) {
        OncePerRequestFilter filter = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                    FilterChain chain) throws ServletException, IOException {
                if (refused(request, roles)) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.setContentType("text/plain;charset=UTF-8");
                    response.getWriter().write("A viewer may not change anything on this sheet.");
                    return;
                }
                chain.doFilter(request, response);
            }
        };
        FilterRegistrationBean<OncePerRequestFilter> registration = new FilterRegistrationBean<>(filter);
        registration.addUrlPatterns("/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    private static boolean refused(HttpServletRequest request, SheetRoleRepository roles) {
        String method = request.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method)) {
            return false;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        Matcher m = SHEET_PATH.matcher(path);
        if (!m.matches()) {
            return false;
        }
        String rest = m.group(2);
        if (rest == null || rest.equals("/") || BULK.contains(rest)) {
            return false;
        }
        String sheetId = URLDecoder.decode(m.group(1).replace("+", "%2B"), StandardCharsets.UTF_8);
        return SheetRole.VIEWER.equals(roles.roleOf(sheetId, Audit.user(request)));
    }
}
