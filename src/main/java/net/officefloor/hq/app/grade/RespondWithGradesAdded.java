package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the sheet's grades, the added one among them. */
public class RespondWithGradesAdded {
    public void respond(@Val ValidGradeAdd add, GradeRepository repository, ObjectResponse<List<GradeResponse>> response) {
        response.send(repository.list(add.sheetId()));
    }
}
