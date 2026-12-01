package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's activity, read from the audit file (it is not a second record): for every user and every
 * event in the sheet's lines, one line {@code <user> <EVENT> <count>}, sorted by user then event. */
public class LoadActivity {
    public void load(@PathVariable("sheetId") String sheetId, Audit audit, Out<AuditLinesResponse> out) {
        Map<String, Map<String, Integer>> counts = new TreeMap<>();
        for (String line : audit.linesFor(sheetId.trim(), null)) {
            String[] tokens = line.split(" ");
            if (tokens.length < 3 || !tokens[2].startsWith("by=")) continue;
            String user = tokens[2].substring("by=".length());
            counts.computeIfAbsent(user, u -> new TreeMap<>()).merge(tokens[0], 1, Integer::sum);
        }
        List<String> lines = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> lines.add(user + " " + event + " " + n)));
        out.set(new AuditLinesResponse(lines));
    }
}
