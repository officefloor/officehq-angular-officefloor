package net.officefloor.hq.app.setting;

import java.util.List;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** The sheet's grades, after the one just retired. */
public class RespondWithGrades {
    public void respond(@Val GradeRetireChange change, SettingsRepository repository, ObjectResponse<List<GradeResponse>> response) {
        response.send(ListGrades.grades(repository, change.sheetId()));
    }
}
