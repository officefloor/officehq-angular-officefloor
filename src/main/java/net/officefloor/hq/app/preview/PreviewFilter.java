package net.officefloor.hq.app.preview;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.history.AsOfFilter;
import net.officefloor.hq.app.history.AsOfSchema;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * A screen with a preview date sends it with every request ({@link #HEADER}). Its reads of a sheet are served as if
 * the sheet's today were that date, over the sheet's current records ({@link PreviewViews}). Every change goes to the
 * live store, under the sheet's real today. An as-of date, when also sent, takes precedence.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class PreviewFilter extends OncePerRequestFilter {

    /** The preview date (yyyy-mm-dd) of the screen making the request. */
    public static final String HEADER = "X-Preview";

    private static final Pattern SHEET_READ = Pattern.compile("^/api/sheets/[^/]+/.+$");

    private final PreviewViews views;

    public PreviewFilter(PreviewViews views) {
        this.views = views;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String preview = request.getHeader(HEADER);
        String asOf = request.getHeader(AsOfFilter.HEADER);
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (preview == null || preview.isBlank() || (asOf != null && !asOf.isBlank())
                || !"GET".equals(request.getMethod()) || !SHEET_READ.matcher(path).matches()) {
            chain.doFilter(request, response);
            return;
        }
        LocalDate date;
        try {
            date = LocalDate.parse(preview.trim());
        } catch (DateTimeParseException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write("The preview date is not a date.");
            return;
        }
        AsOfSchema.usePreview(views.schemaFor(date));
        try {
            chain.doFilter(request, response);
        } finally {
            AsOfSchema.usePreview(null);
        }
    }
}
