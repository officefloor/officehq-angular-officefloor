package net.officefloor.hq.app.audit;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with the sheet's audit lines read from the audit file, newest first, filtered by person name when given. */
public class ListAuditLines {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "name", required = false) String name,
            Audit audit, ObjectResponse<List<String>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        response.send(audit.linesFor(id, name));
    }
}
