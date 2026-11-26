package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Counts the audit lines of the sheet named by the path by the user who made them ({@code by=}) and their event,
 * giving one line {@code <user> <EVENT> <count>} each, sorted by user then event. It reads the file; it writes nothing.
 */
public class LoadActivity {

    public void load(@PathVariable("sheetId") String sheetId, Audit audit, Out<Activity> activity)
            throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        String sheetField = " sheet=" + id + " by=";
        Map<String, Map<String, Integer>> counts = new TreeMap<>();
        for (String line : audit.lines()) {
            int space = line.indexOf(' ');
            if (space < 0 || !line.startsWith(sheetField, space)) {
                continue;
            }
            String event = line.substring(0, space);
            int start = space + sheetField.length();
            int end = line.indexOf(' ', start);
            String user = end < 0 ? line.substring(start) : line.substring(start, end);
            counts.computeIfAbsent(user, u -> new TreeMap<>()).merge(event, 1, Integer::sum);
        }
        List<String> lines = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> lines.add(user + " " + event + " " + n)));
        activity.set(new Activity(lines));
    }
}
