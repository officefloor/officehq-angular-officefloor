package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/grades: every grade of the sheet and whether it is retired. */
public class ListGrades {
    public void list(@PathVariable("sheetId") String sheetId, GradeStore store, ObjectResponse<List<Grade>> response)
            throws InvalidSheetRequestException {
        response.send(store.list(SheetIds.check(sheetId)));
    }
}
