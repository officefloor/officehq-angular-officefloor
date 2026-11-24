package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * GET /api/sheets/{sheetId}/audit?name=: the sheet's audit lines as the file holds them, newest
 * first. With a name, only the lines carrying name=&lt;name&gt; or person=&lt;name&gt;, names
 * compared with case and surrounding spaces ignored.
 */
public class ListAudit {

    /** Where a field starts: a space before a key=. A value runs up to the next field. */
    private static final Pattern FIELD = Pattern.compile(" (?=[A-Za-z][A-Za-z0-9_-]*=)");

    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "name", required = false) String name, Audit audit,
            ObjectResponse<List<String>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String wanted = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        List<String> lines = new ArrayList<>(audit.lines(sheet));
        if (!wanted.isEmpty()) lines.removeIf(l -> !about(l, wanted));
        java.util.Collections.reverse(lines);
        response.send(lines);
    }

    private static boolean about(String line, String wanted) {
        for (String field : FIELD.split(line)) {
            int eq = field.indexOf('=');
            if (eq < 0) continue;
            String key = field.substring(0, eq);
            if (key.equals("name") || key.equals("person")) {
                if (field.substring(eq + 1).trim().toLowerCase(Locale.ROOT).equals(wanted)) return true;
            }
        }
        return false;
    }
}
