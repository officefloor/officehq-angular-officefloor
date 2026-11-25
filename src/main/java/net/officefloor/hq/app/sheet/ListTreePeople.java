package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * GET /api/sheets/{sheetId}/tree/people: the whole tree of the sheet is its topmost ancestor (walking
 * up the parent links) and every sheet below it. Returns the people of the tree's other sheets (the
 * sheet itself left out), the sheets by id and each sheet's people in list order, with the grade in
 * force on that sheet's today and the due-total that sheet shows (null when n/a).
 */
public class ListTreePeople {

    /** One person of a sheet of the tree. */
    public record TreePerson(String sheet, String name, String grade, String dueTotal) {
    }

    public void list(@PathVariable("sheetId") String sheetId, JdbcTemplate jdbc, Rollup rollup,
            PersonStore personStore, SheetStore sheetStore, ObjectResponse<List<TreePerson>> response) {
        String self = sheetId == null ? "" : sheetId.trim();
        // the root: walk up the parent links (stopping at a loop)
        Set<String> up = new HashSet<>();
        String root = self;
        up.add(root);
        while (true) {
            List<String> p = jdbc.queryForList("SELECT parent_id FROM sheet WHERE id = ?", String.class, root);
            String parent = p.isEmpty() ? null : p.get(0);
            if (parent == null || parent.isBlank() || !up.add(parent)) break;
            root = parent;
        }
        // every sheet below the root
        Set<String> tree = new TreeSet<>();
        tree.add(root);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            String parent = queue.poll();
            for (String child : jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ? ORDER BY id",
                    String.class, parent))
                if (tree.add(child)) queue.add(child);
        }
        tree.remove(self);
        List<TreePerson> out = new ArrayList<>();
        for (String s : tree) {
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, s);
            if (n == null || n == 0) continue;
            Rollup.Snapshot snap = rollup.snapshot(s);
            LocalDate today = sheetStore.today(s);
            String day = today == null ? null : today.toString();
            for (Person p : personStore.list(s)) {
                Rollup.Figures f = snap.people().get(p.id());
                String due = f == null || "n/a".equals(f.dueTotal()) ? null : f.dueTotal();
                String grade = p.grades() == null ? p.grade() : p.gradeOn(day);
                out.add(new TreePerson(s, p.name(), grade, due));
            }
        }
        response.send(out);
    }
}
