package net.officefloor.hq.app.period;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a soft close of a period before anything is written: as a close, but the period must be open. */
public class ValidateSoftClose {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("periodId") String periodId,
            @RequestBody CloseRequest request, SettingRepository viewerRoles, PeriodRepository repository,
            Out<ValidClose> close) throws InvalidPeriodException {
        close.set(ValidateClose.check(sheetId, periodId, request, viewerRoles, repository, viewerRoles, true));
    }
}
