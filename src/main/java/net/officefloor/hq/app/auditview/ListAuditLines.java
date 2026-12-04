package net.officefloor.hq.app.auditview;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * GET /api/sheets/{sheetId}/audit?name=: the sheet's audit lines exactly as the file holds them,
 * newest first; with a name, only the lines carrying name=&lt;it&gt; or person=&lt;it&gt; (names compared
 * ignoring case and surrounding spaces), followed — when the person of that name was transferred here —
 * by the lines about them from the sheet they came from, newest first, as that sheet's lines are held.
 * Reads the audit file; records nothing.
 */
public class ListAuditLines {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "name", required = false) String name, Audit audit, PersonStore people,
            ObjectResponse<List<String>> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        List<String> lines = new ArrayList<>(audit.lines(sheet, name));
        if (name != null && !name.isBlank()) {
            String origin = people.originOf(sheet, name);
            if (origin != null && !origin.equals(sheet)) {
                lines.addAll(audit.lines(origin, name));
            }
        }
        response.send(lines);
    }
}
