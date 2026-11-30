package net.officefloor.hq.app.period;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a reopen of a period before anything is written: a signed-in user, a loaded sheet (locked so
 * a reopen and claim changes are taken one at a time), a user whose role may reopen (the sheet's permission matrix), a period on the sheet that is closed.
 */
public class ValidateReopen {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("periodId") String periodId,
            @RequestBody CloseRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles, PeriodRepository repository, SettingRepository settings,
            Out<ValidReopen> reopen) throws InvalidPeriodException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidPeriodException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPeriodException("Sign in first.");
        }
        if (id.isEmpty() || !repository.lockSheet(id)) {
            throw new InvalidPeriodException("Load the sheet first.");
        }
        long period;
        try {
            period = Long.parseLong(periodId == null ? "" : periodId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPeriodException("That period is not on this sheet.");
        }
        Period found = repository.find(id, period)
                .orElseThrow(() -> new InvalidPeriodException("That period is not on this sheet."));
        if (!settings.allows(id, by, "reopen")) {
            throw new InvalidPeriodException(settings.refusal(id, "reopen", "reopen a period"));
        }
        if (!found.closed()) {
            throw new InvalidPeriodException("That period is not closed.");
        }
        if (repository.isLocked(found.id())) {
            throw new InvalidPeriodException("That period is locked.");
        }
        reopen.set(new ValidReopen(by, found));
    }
}
