package net.officefloor.hq.app.period;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a lock of a period before anything is written: a signed-in steward, a loaded sheet (locked so
 * changes are taken one at a time), a period on the sheet that is not yet locked.
 */
public class ValidateLock {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("periodId") String periodId,
            @RequestBody CloseRequest request, PeriodRepository repository, SettingRepository settings,
            Out<ValidLock> out) throws InvalidPeriodException {
        out.set(PeriodLocks.check(sheetId, periodId, request, repository, settings, true));
    }
}
