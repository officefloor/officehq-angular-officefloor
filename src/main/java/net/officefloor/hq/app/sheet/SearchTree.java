package net.officefloor.hq.app.sheet;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * GET /api/sheets/{sheetId}/search?text=: over the sheet and every other sheet of its tree (up the
 * parent links to the root, then the root and all its descendants), every person whose name or an
 * alias contains the text, ignoring case; one line per person as {@code <sheet id> <name> (<grade in force on that sheet's today>) <due-total>}
 * (the due-total as that sheet shows it now), the sheet's own people first in list order, then the
 * other sheets' by sheet id, each sheet's in list order.
 */
public class SearchTree {

    /** The result lines, in order. */
    public record SearchResult(List<String> lines) {
    }

    public void search(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "text", required = false) String text, JdbcTemplate jdbc, PersonStore people,
            Rollup rollup, SheetStore sheets, ObjectResponse<SearchResult> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String needle = text == null ? "" : text.toLowerCase(Locale.ROOT);
        List<String> lines = new ArrayList<>();
        addMatches(sheet, needle, people, rollup, sheets, lines);
        for (String other : new TreeSet<>(treeOf(sheet, jdbc))) {
            if (other.equals(sheet)) continue;
            addMatches(other, needle, people, rollup, sheets, lines);
        }
        response.send(new SearchResult(lines));
    }

    private static void addMatches(String sheet, String needle, PersonStore people, Rollup rollup, SheetStore sheets,
            List<String> out) {
        List<Person> list = people.list(sheet);
        if (list.isEmpty()) return;
        java.time.LocalDate today = sheets.today(sheet);
        String on = today == null ? null : today.toString();
        Rollup.Snapshot snapshot = rollup.snapshot(sheet);
        for (Person p : list) {
            if (!matches(p, needle)) continue;
            Rollup.Figures f = snapshot.people().get(p.id());
            out.add(sheet + " " + p.name() + " (" + p.gradeOn(on) + ") " + (f == null ? "n/a" : f.dueTotal()));
        }
    }

    private static boolean matches(Person p, String needle) {
        if (p.name() != null && p.name().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (p.aliases() != null)
            for (String a : p.aliases()) if (a.toLowerCase(Locale.ROOT).contains(needle)) return true;
        return false;
    }

    /** Every sheet of the sheet's tree, the sheet included: up the parent links to the root, then the
     *  root and all its descendants. */
    private static Set<String> treeOf(String sheetId, JdbcTemplate jdbc) {
        Set<String> up = new LinkedHashSet<>();
        String root = sheetId;
        up.add(root);
        while (true) {
            List<String> found = jdbc.queryForList("SELECT parent_id FROM sheet WHERE id = ?", String.class, root);
            String parent = found.isEmpty() ? null : found.get(0);
            if (parent == null || !up.add(parent)) break;
            root = parent;
        }
        Set<String> tree = new LinkedHashSet<>();
        tree.add(root);
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            String at = queue.poll();
            for (String child : jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ?", String.class, at))
                if (tree.add(child)) queue.add(child);
        }
        tree.add(sheetId);
        return tree;
    }
}
