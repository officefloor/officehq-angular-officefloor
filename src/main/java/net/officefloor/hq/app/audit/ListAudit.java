package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * GET /api/sheets/{sheetId}/audit?name=: the sheet's audit lines as the file holds them, newest
 * first. With a name, only the lines carrying name=&lt;name&gt; or person=&lt;name&gt;, names
 * compared with case and surrounding spaces ignored. When the person of that name on the sheet was
 * transferred to it, their lines from the sheet they came from follow, newest first, exactly as
 * written there, up to the line recording their transfer to this sheet. With a name, the matching
 * lines of the sheet's descendants come between the two: each descendant's lines newest first, the
 * descendants ordered by id.
 */
public class ListAudit {

    /** Where a field starts: a space before a key=. A value runs up to the next field. */
    private static final Pattern FIELD = Pattern.compile(" (?=[A-Za-z][A-Za-z0-9_-]*=)");

    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "name", required = false) String name, Audit audit, PersonStore people,
            JdbcTemplate jdbc, ObjectResponse<List<String>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String wanted = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        List<String> lines = new ArrayList<>(audit.lines(sheet));
        if (!wanted.isEmpty()) lines.removeIf(l -> !about(l, wanted));
        java.util.Collections.reverse(lines);
        if (!wanted.isEmpty()) {
            for (String descendant : descendants(sheet, jdbc)) {
                List<String> there = new ArrayList<>(audit.lines(descendant));
                there.removeIf(l -> !about(l, wanted));
                java.util.Collections.reverse(there);
                lines.addAll(there);
            }
        }
        if (!wanted.isEmpty()) lines.addAll(fromOrigin(sheet, wanted, audit, people));
        response.send(lines);
    }

    /** The sheet's descendants (its children, theirs and so on, each once, the sheet itself never),
     *  ordered by id. */
    private static List<String> descendants(String sheet, JdbcTemplate jdbc) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(sheet);
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        queue.add(sheet);
        List<String> out = new ArrayList<>();
        while (!queue.isEmpty()) {
            String parent = queue.poll();
            for (String child : jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ? ORDER BY id",
                    String.class, parent))
                if (seen.add(child)) {
                    queue.add(child);
                    out.add(child);
                }
        }
        java.util.Collections.sort(out);
        return out;
    }

    /** The lines about the person named {@code wanted} on the sheet they were transferred from, up to
     *  the last line there recording their transfer to {@code sheet}, newest first; none when the
     *  person of that name was not transferred. */
    private static List<String> fromOrigin(String sheet, String wanted, Audit audit, PersonStore people) {
        Person person = people.findByName(sheet, wanted);
        if (person == null || person.origin() == null
                || !person.name().trim().toLowerCase(Locale.ROOT).equals(wanted)) return List.of();
        String origin = person.origin();
        List<String> there = new ArrayList<>(audit.lines(origin));
        int last = -1;
        for (int i = 0; i < there.size(); i++) {
            String l = there.get(i);
            if (l.startsWith("PERSON_TRANSFERRED ") && about(l, wanted) && has(l, "to", sheet)) last = i;
        }
        List<String> out = new ArrayList<>();
        for (int i = last < 0 ? there.size() - 1 : last; i >= 0; i--)
            if (about(there.get(i), wanted)) out.add(there.get(i));
        return out;
    }

    private static boolean has(String line, String key, String value) {
        for (String field : FIELD.split(line)) {
            int eq = field.indexOf('=');
            if (eq > 0 && field.substring(0, eq).equals(key) && field.substring(eq + 1).trim().equals(value)) return true;
        }
        return false;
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
