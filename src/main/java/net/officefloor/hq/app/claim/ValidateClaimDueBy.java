package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimDueBy {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid ClaimDueByRequest request, Out<ClaimDueBy> body)
            throws InvalidClaimException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String date = request.dueBy() == null ? "" : request.dueBy().trim();
        if (date.isEmpty()) {
            throw new InvalidClaimException("Pick the claim's new due-by.");
        }
        try {
            body.set(new ClaimDueBy(request.user().trim(), LocalDate.parse(date)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The new due-by must be yyyy-mm-dd.");
        }
    }
}
