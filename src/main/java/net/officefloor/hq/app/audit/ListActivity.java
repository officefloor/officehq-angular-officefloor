package net.officefloor.hq.app.audit;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's activity: one "<user> <EVENT> <count>" line per user and event, sorted by user then event. */
public class ListActivity {
    public void list(@PathVariable("sheetId") String sheetId, Audit audit, ObjectResponse<List<String>> response) {
        response.send(audit.activityFor(sheetId == null ? "" : sheetId.trim()));
    }
}
