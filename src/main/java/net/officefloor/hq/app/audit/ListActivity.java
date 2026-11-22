package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The sheet's activity: for every user and every event in the sheet's audit lines, one line
 * "&lt;user&gt; &lt;EVENT&gt; &lt;count&gt;", sorted by user then event. It reads the file; it is not a second record.
 */
public class ListActivity {

    public void list(@PathVariable("sheetId") String sheetId, Audit audit, ObjectResponse<List<String>> response) {
        String here = sheetId == null ? "" : sheetId.trim();
        Map<String, Map<String, Integer>> counts = new TreeMap<>();
        for (String line : audit.linesOf(here)) {
            String[] parts = line.split(" ", 4);
            if (parts.length < 3 || !parts[2].startsWith("by=")) {
                continue;
            }
            String user = parts[2].substring("by=".length());
            counts.computeIfAbsent(user, u -> new TreeMap<>()).merge(parts[0], 1, Integer::sum);
        }
        List<String> lines = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> lines.add(user + " " + event + " " + n)));
        response.send(lines);
    }
}
