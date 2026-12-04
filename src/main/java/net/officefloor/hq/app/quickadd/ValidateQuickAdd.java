package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimRules;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.person.PersonRules;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetIds;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a quick-add by the person form's and the claim form's rules before anything is written. */
public class ValidateQuickAdd {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody QuickAddRequest request,
            SettingsStore settings, net.officefloor.hq.app.grade.GradeStore grades, Out<QuickAddFields> fields)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        // a retired default grade falls back to A
        String grade = grades.defaultFor(sheet, settings.defaultGrade(sheet));
        QuickAddRequest r = request == null ? new QuickAddRequest(null, null) : request;
        fields.set(new QuickAddFields(PersonRules.check(new PersonRequest(r.name(), grade, null, null, null, null)),
                ClaimRules.check(new ClaimRequest(r.amount(), null, ""))));
    }
}
