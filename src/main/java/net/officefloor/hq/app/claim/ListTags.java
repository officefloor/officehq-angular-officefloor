package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/tags: every tag ever used on the sheet's claims, sorted. */
public class ListTags {
    public void list(@PathVariable("sheetId") String sheetId, ClaimStore store, ObjectResponse<List<String>> response) {
        response.send(store.tags(sheetId == null ? "" : sheetId.trim()));
    }
}
