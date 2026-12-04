package net.officefloor.hq.app.auditview;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * GET /api/sheets/{sheetId}/audit?name=: the sheet's audit lines exactly as the file holds them,
 * newest first; with a name, only the lines carrying name=&lt;it&gt; or person=&lt;it&gt; (names compared
 * ignoring case and surrounding spaces), followed — when the person of that name was transferred here —
 * by the matching lines of the sheet's descendants (the sheets naming it as their parent, and theirs in turn;
 * each sheet's lines newest first, sheets in id order), then — when the person of that name was transferred
 * here — by the lines about them from the sheet they came from, newest first, as that sheet's lines are held.
 * Reads the audit file; records nothing.
 */
public class ListAuditLines {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "name", required = false) String name, Audit audit, PersonStore people,
            SettingsStore settings,
            ObjectResponse<List<String>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        List<String> lines = new ArrayList<>(audit.lines(sheet, name));
        if (name != null && !name.isBlank()) {
            for (String descendant : descendants(settings, sheet)) {
                lines.addAll(audit.lines(descendant, name));
            }
            String origin = people.originOf(sheet, name);
            if (origin != null && !origin.equals(sheet)) {
                lines.addAll(audit.lines(origin, name));
            }
        }
        response.send(lines);
    }

    /** The sheet's descendants, in id order, the sheet itself left out, stopping at a repeat. */
    private static Set<String> descendants(SettingsStore settings, String sheet) {
        Set<String> found = new TreeSet<>();
        Deque<String> todo = new ArrayDeque<>();
        todo.add(sheet);
        while (!todo.isEmpty()) {
            for (String child : settings.jdbc().queryForList("SELECT id FROM sheet WHERE parent = ?",
                    String.class, todo.poll())) {
                if (!child.equals(sheet) && found.add(child)) {
                    todo.add(child);
                }
            }
        }
        return found;
    }
}
