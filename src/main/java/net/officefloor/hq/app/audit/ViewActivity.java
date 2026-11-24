package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Read a sheet's activity: for every user (the {@code by=} field) and every event (the line's first
 *  word) in the sheet's audit lines, one line {@code <user> <EVENT> <count>}, sorted by user then event.
 *  Nothing is saved or audited. */
public class ViewActivity {

    public void view(@PathVariable("sheetId") String sheetId, Audit audit,
            ObjectResponse<AuditViewResponse> response) {
        Map<String, Map<String, Integer>> counts = new TreeMap<>();
        for (String line : audit.linesOf(sheetId.trim())) {
            String[] parts = line.split(" ");
            if (parts.length < 3 || !parts[2].startsWith("by=")) {
                continue;
            }
            String user = parts[2].substring("by=".length());
            counts.computeIfAbsent(user, u -> new TreeMap<>()).merge(parts[0], 1, Integer::sum);
        }
        List<String> lines = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> lines.add(user + " " + event + " " + n)));
        response.send(new AuditViewResponse(lines));
    }
}
