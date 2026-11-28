package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's grades, and its retired grades (as they stood at the end of the as-of date, when given). */
public class ListGrades {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            GradeRepository grades, ObjectResponse<GradesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> new GradesResponse(grades.all(id), grades.retired(id)),
                jdbc -> {
                    GradeRepository g = new GradeRepository(jdbc);
                    // A grade code, once added, is listed whatever the as-of date.
                    return new GradesResponse(grades.all(id), g.retired(id));
                }));
    }
}
