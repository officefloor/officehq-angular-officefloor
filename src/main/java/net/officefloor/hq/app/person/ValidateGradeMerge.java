package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and validate a grade merge on a sheet that exists: by a steward only, two different grades of the sheet,
 * the one merged into not retired (the person form would refuse it).
 */
public class ValidateGradeMerge {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GradeMergeRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<GradeMergeChange> out) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPersonException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPersonException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.roleOf(id, user) != Role.STEWARD) {
            throw new InvalidPersonException("Only a steward can merge grades");
        }
        String from = request.from() == null ? "" : request.from().trim();
        String into = request.into() == null ? "" : request.into().trim();
        if (!SettingsRepository.GRADES.contains(from) || !SettingsRepository.GRADES.contains(into)) {
            throw new InvalidPersonException("The grades must be A, B or C");
        }
        if (from.equals(into)) {
            throw new InvalidPersonException("Choose two different grades to merge");
        }
        PersonRules.refuseRetired(id, into, settings);
        out.set(new GradeMergeChange(id, user, from, into));
    }
}
