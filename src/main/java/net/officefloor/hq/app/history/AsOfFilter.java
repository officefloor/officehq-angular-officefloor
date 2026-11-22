package net.officefloor.hq.app.history;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.rate.RateRepository;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * A screen showing an as-of date sends it with every request ({@link #HEADER}). Its reads of a sheet (and the load of
 * the sheet) are served from the sheet as it stood at the end of that date; every change is refused, writing nothing.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AsOfFilter extends OncePerRequestFilter {

    /** The as-of date (yyyy-mm-dd) of the screen making the request. */
    public static final String HEADER = "X-As-Of";

    static final String REFUSED = "Nothing can be changed while the sheet is shown as of a date.";

    private static final Pattern SHEET = Pattern.compile("^/api/sheets/([^/]+)(/.*)?$");

    private final AsOfViews views;
    private final RateRepository rates;

    public AsOfFilter(AsOfViews views, RateRepository rates) {
        this.views = views;
        this.rates = rates;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String asOf = request.getHeader(HEADER);
        String path = request.getRequestURI().substring(request.getContextPath().length());
        Matcher m = SHEET.matcher(path);
        if (asOf == null || asOf.isBlank() || !m.matches()) {
            chain.doFilter(request, response);
            return;
        }
        if (isTreeRead(request, m.group(2))) {
            // each sheet of the tree is read as it stood then by the read itself (AsOfSheets)
            LocalDate date;
            try {
                date = LocalDate.parse(asOf.trim());
            } catch (DateTimeParseException e) {
                refuse(response, "The as-of date is not a date.");
                return;
            }
            AsOfSheets.useDate(date);
            try {
                chain.doFilter(request, response);
            } finally {
                AsOfSheets.useDate(null);
                AsOfSheets.leave();
            }
            return;
        }
        boolean load = m.group(2) == null && "POST".equals(request.getMethod());
        if (!load && !"GET".equals(request.getMethod())) {
            refuse(response, REFUSED);
            return;
        }
        LocalDate date;
        try {
            date = LocalDate.parse(asOf.trim());
        } catch (DateTimeParseException e) {
            refuse(response, "The as-of date is not a date.");
            return;
        }
        String sheetId = URLDecoder.decode(m.group(1), StandardCharsets.UTF_8).trim();
        String schema = views.schemaFor(sheetId, date);
        // the parent sheets whose rates fill this sheet's, each as it stood then too
        java.util.Map<String, String> ancestors = new java.util.HashMap<>();
        for (String a : rates.ancestors(sheetId)) {
            String s = views.schemaFor(a, date);
            if (s != null) {
                ancestors.put(a, s);
            }
        }
        AsOfSchema.use(schema);
        AsOfSchema.useAncestors(ancestors);
        try {
            chain.doFilter(request, response);
        } finally {
            AsOfSchema.use(null);
            AsOfSchema.useAncestors(null);
        }
    }

    /** The consolidated figures over the tree: every sheet of it is read as it stood on the as-of date. */
    private static boolean isTreeRead(HttpServletRequest request, String rest) {
        return "GET".equals(request.getMethod()) && "/descendant-figures".equals(rest);
    }

    private static void refuse(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_CONFLICT);
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write(message);
    }
}
