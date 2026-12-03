package net.officefloor.hq.app.grade;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithGrades {
    public void respond(@Val GradesResponse grades, ObjectResponse<GradesResponse> response) {
        response.send(grades);
    }
}
