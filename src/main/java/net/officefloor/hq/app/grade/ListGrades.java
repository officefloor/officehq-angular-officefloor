package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's retired grades (as they stood at the end of the as-of date, when given). */
public class ListGrades {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            GradeRepository grades, ObjectResponse<GradesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> new GradesResponse(grades.retired(id)),
                jdbc -> new GradesResponse(new GradeRepository(jdbc).retired(id))));
    }
}
