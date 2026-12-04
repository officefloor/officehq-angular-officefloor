package net.officefloor.hq.app.auditview;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * GET /api/sheets/{sheetId}/activity: for every user and every event in the sheet's audit lines, one line
 * "&lt;user&gt; &lt;EVENT&gt; &lt;count&gt;", sorted by user then event. Reads the audit file; records nothing.
 */
public class ListActivity {
    public void list(@PathVariable("sheetId") String sheetId, Audit audit, ObjectResponse<List<String>> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Map<String, Map<String, Integer>> counts = new TreeMap<>();
        for (String line : audit.lines(sheet, null)) {
            String[] parts = line.split(" ");
            if (parts.length < 3 || !parts[2].startsWith("by=")) {
                continue;
            }
            String user = parts[2].substring("by=".length());
            counts.computeIfAbsent(user, u -> new TreeMap<>()).merge(parts[0], 1, Integer::sum);
        }
        List<String> out = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> out.add(user + " " + event + " " + n)));
        response.send(out);
    }
}
