package net.officefloor.hq.app.grade;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/grades: add a grade (one to three capital letters, not yet a grade of the
 * sheet), audit it (GRADE_ADDED) and answer with it. Anything else is refused, writing nothing.
 */
public class AddGrade {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody GradeRequest request, GradeStore store,
            SettingsStore settings, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, ObjectResponse<Grade> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        if (settings.isArchived(sheet)) {
            throw new InvalidSheetRequestException("The sheet is archived: nothing on it can be changed.");
        }
        Grade added = store.add(sheet, request == null ? null : request.grade());
        audit.record("GRADE_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " grade=" + added.grade());
        response.send(added);
    }
}
