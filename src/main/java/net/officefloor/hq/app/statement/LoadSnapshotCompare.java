package net.officefloor.hq.app.statement;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Compare two snapshot dates (GET /api/sheets/{sheetId}/snapshot-compare?from=&to=): per person in list order,
 * "<name> <then> <now>" — {@code then} the due-total of the SNAPSHOT written when the sheet's today was changed away
 * from the from-date (empty when there is none; the latest when there are several), {@code now} likewise for the
 * to-date, or the person's due-total now when the to-date is blank. Each line is trimmed: an empty figure leaves no
 * trailing space.
 */
public class LoadSnapshotCompare {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "to", required = false) String to, PersonRepository people, Rollup rollup,
            Out<SnapshotCompareResponse> out) {
        String id = sheetId.trim();
        String fromDay = from == null ? "" : from.trim();
        String toDay = to == null ? "" : to.trim();
        Map<Long, Rollup.Figures> figures = toDay.isEmpty() ? rollup.take(id).people() : Map.of();
        List<String> lines = new ArrayList<>();
        for (PersonResponse p : people.list(id)) {
            String then = snapshot(p, fromDay);
            String now;
            if (toDay.isEmpty()) {
                Rollup.Figures f = figures.get(p.id());
                now = f == null ? "" : f.dueTotal();
            } else {
                now = snapshot(p, toDay);
            }
            StringBuilder line = new StringBuilder(p.name());
            if (!then.isEmpty()) {
                line.append(' ').append(then);
            }
            if (!now.isEmpty()) {
                line.append(' ').append(now);
            }
            lines.add(line.toString().trim());
        }
        out.set(new SnapshotCompareResponse(lines));
    }

    /** The due-total of the latest snapshot line kept for the day ("<day> <due-total>"); empty when none. */
    private static String snapshot(PersonResponse p, String day) {
        if (day.isEmpty() || p.snapshots() == null) {
            return "";
        }
        String found = "";
        for (String s : p.snapshots()) {
            int space = s.indexOf(' ');
            if (space > 0 && s.substring(0, space).equals(day)) {
                found = s.substring(space + 1).trim();
            }
        }
        return found;
    }
}
