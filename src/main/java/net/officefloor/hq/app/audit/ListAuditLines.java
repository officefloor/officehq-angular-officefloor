package net.officefloor.hq.app.audit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Responds with the sheet's audit lines read from the audit file, newest first, filtered by person name when
 * given. Filtered by a name, the lines about them on the sheet's descendants follow (each sheet's lines newest
 * first, the sheets by id); then, when the person so named was transferred here, the lines about them from the
 * sheet they came from, newest first, each as that sheet's file holds it.
 */
public class ListAuditLines {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "name", required = false) String name,
            Audit audit, PersonRepository people, JdbcTemplate jdbc, ObjectResponse<List<String>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        List<String> lines = new ArrayList<>(audit.linesFor(id, name));
        if (name != null && !name.isBlank()) {
            for (String descendant : descendantsOf(jdbc, id)) lines.addAll(audit.linesFor(descendant, name));
            String origin = people.originOf(id, name);
            if (origin != null && !origin.equals(id)) lines.addAll(audit.linesFor(origin, name));
        }
        response.send(lines);
    }

    /** The sheet's descendants among the sheets that exist, each once, the sheet itself never, ordered by id. */
    private static Set<String> descendantsOf(JdbcTemplate jdbc, String id) {
        Set<String> seen = new HashSet<>();
        seen.add(id);
        Set<String> out = new TreeSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(id);
        while (!queue.isEmpty()) {
            String at = queue.poll();
            for (String child : jdbc.queryForList("SELECT s.sheet_id FROM sheet_setting s JOIN sheet h ON h.id = s.sheet_id"
                    + " WHERE s.setting_key = ? AND s.setting_value = ?", String.class, SettingRepository.PARENT, at)) {
                if (!seen.add(child)) continue;
                out.add(child);
                queue.add(child);
            }
        }
        return out;
    }
}
