package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/grades: the sheet's grades, in order, each with whether it is retired. */
public class ListGrades {
    public void list(@PathVariable("sheetId") String sheetId, GradeStore store, ObjectResponse<List<Grade>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
