package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/grades/retire: retire a grade, audit it and answer with it. */
public class RetireGrade {
    public void retire(@PathVariable("sheetId") String sheetId, @RequestBody GradeRequest request, GradeStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Grade> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Grade retired = store.retire(sheet, request == null ? null : request.grade());
        audit.record("GRADE_RETIRED sheet=" + sheet + " by=" + SignedInUser.name(user) + " grade=" + retired.grade());
        response.send(retired);
    }
}
