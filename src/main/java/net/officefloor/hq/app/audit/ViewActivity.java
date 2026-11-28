package net.officefloor.hq.app.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The sheet's activity: for every user and every event in the sheet's audit lines, one line
 * "&lt;user&gt; &lt;EVENT&gt; &lt;count&gt;", sorted by user then event. It only reads the audit file.
 */
public class ViewActivity {

    public void view(@PathVariable("sheetId") String sheetId, Audit audit,
            ObjectResponse<ActivityResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        Map<String, Map<String, Integer>> counts = new TreeMap<>();
        for (String line : audit.linesFor(id)) {
            String[] parts = line.split(" ");
            if (parts.length < 3 || !parts[2].startsWith("by=")) continue;
            String user = parts[2].substring("by=".length());
            counts.computeIfAbsent(user, u -> new TreeMap<>()).merge(parts[0], 1, Integer::sum);
        }
        List<String> lines = new ArrayList<>();
        counts.forEach((user, events) -> events.forEach((event, n) -> lines.add(user + " " + event + " " + n)));
        response.send(new ActivityResponse(lines));
    }
}
