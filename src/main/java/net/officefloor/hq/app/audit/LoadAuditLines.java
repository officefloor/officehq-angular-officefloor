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
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Reads the sheet's lines from the audit file (it is not a second record), optionally about one person;
 * with a person, followed by the lines about them on each of the sheet's descendants (sheets by id), then,
 * for a person transferred in, the lines about them on the sheet they came from. */
public class LoadAuditLines {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "name", required = false) String name, Audit audit, PersonRepository people,
            SettingsRepository settings, Out<AuditLinesResponse> out) {
        String id = sheetId.trim();
        List<String> lines = new ArrayList<>(audit.linesFor(id, name));
        if (name != null && !name.trim().isEmpty()) {
            // the sheet's descendants (its children, their children and so on), each sheet's lines newest first
            for (String descendant : descendants(id, settings)) {
                lines.addAll(audit.linesFor(descendant, name));
            }
        }
        // a person transferred in: after this sheet's lines about them, the lines about them on the sheet they came from
        people.originOf(id, name).ifPresent(origin -> lines.addAll(audit.linesFor(origin, name)));
        out.set(new AuditLinesResponse(lines));
    }

    /** Every descendant of the sheet, the sheet itself left out, sorted by id. */
    private static Set<String> descendants(String id, SettingsRepository settings) {
        Set<String> seen = new HashSet<>();
        seen.add(id);
        Set<String> found = new TreeSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(id);
        while (!queue.isEmpty()) {
            for (String child : settings.children(queue.poll())) {
                if (seen.add(child)) {
                    found.add(child);
                    queue.add(child);
                }
            }
        }
        return found;
    }
}
