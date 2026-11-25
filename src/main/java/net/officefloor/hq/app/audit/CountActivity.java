package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * GET /api/sheets/{sheetId}/activity: for every user (by=) and every event in the sheet's audit
 * lines, one line {@code <user> <EVENT> <count>}, sorted by user then event. Reads the file on each
 * request; it keeps no count of its own.
 */
public class CountActivity {

    public void count(@PathVariable("sheetId") String sheetId, Audit audit, ObjectResponse<List<String>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        Map<String, Map<String, Integer>> counts = new TreeMap<>();
        for (String line : audit.lines(sheet)) {
            String[] parts = line.split(" ", 4);
            if (parts.length < 3 || !parts[2].startsWith("by=")) continue;
            String user = parts[2].substring(3);
            counts.computeIfAbsent(user, u -> new TreeMap<>()).merge(parts[0], 1, Integer::sum);
        }
        List<String> out = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> out.add(user + " " + event + " " + n)));
        response.send(out);
    }
}
