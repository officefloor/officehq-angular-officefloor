package net.officefloor.hq.app.period;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a close of a period before anything is written: a signed-in user, a loaded sheet (locked so
 * a close and claim changes are taken one at a time), a user whose role may close (the sheet's
 * permission matrix), a period on the sheet that is not yet closed (a soft-closed one may be closed).
 */
public class ValidateClose {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("periodId") String periodId,
            @RequestBody CloseRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles, PeriodRepository repository, SettingRepository settings,
            Out<ValidClose> close)
            throws InvalidPeriodException {
        close.set(check(sheetId, periodId, request, viewerRoles, repository, settings, false));
    }

    /** The checked close (soft when soft): a soft close needs an open period, a close one not fully closed. */
    static ValidClose check(String sheetId, String periodId, CloseRequest request,
            net.officefloor.hq.app.setting.SettingRepository viewerRoles, PeriodRepository repository,
            SettingRepository settings, boolean soft) throws InvalidPeriodException {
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
        if (!settings.allows(id, by, "close")) {
            throw new InvalidPeriodException(settings.refusal(id, "close", "close a period"));
        }
        if (found.closed() && (soft || !found.soft())) {
            throw new InvalidPeriodException(found.soft() ? "That period is already soft-closed."
                    : "That period is already closed.");
        }
        return new ValidClose(by, found, soft);
    }
}
