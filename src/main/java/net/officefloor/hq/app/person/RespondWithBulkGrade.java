package net.officefloor.hq.app.person;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people a bulk grade changed. */
public class RespondWithBulkGrade {
    public void respond(@Parameter BulkGradeResponse result, ObjectResponse<BulkGradeResponse> response) {
        response.send(result);
    }
}
