package net.officefloor.hq.app.grade;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the sheet's grades, each with whether it is retired. */
public class RespondWithGrades {
    public void respond(@Val ValidGradeRetire retire, GradeRepository repository, ObjectResponse<List<GradeResponse>> response) {
        response.send(repository.list(retire.sheetId()));
    }
}
