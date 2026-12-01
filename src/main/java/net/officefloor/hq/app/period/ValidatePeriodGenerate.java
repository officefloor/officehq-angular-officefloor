package net.officefloor.hq.app.period;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePeriodGenerate {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid PeriodGenerateRequest request, Out<ValidPeriodGenerate> body)
            throws ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        body.set(new ValidPeriodGenerate(request.user().trim(), request.from() == null ? "" : request.from().trim(),
                request.to() == null ? "" : request.to().trim(),
                request.fiscalYear() == null ? null : request.fiscalYear().trim(),
                request.quarterYear() == null ? null : request.quarterYear().trim()));
    }
}
