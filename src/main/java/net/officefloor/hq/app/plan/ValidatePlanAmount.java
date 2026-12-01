package net.officefloor.hq.app.plan;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import net.officefloor.hq.app.claim.ClaimAmount;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a plan's new amount by the claim form's rule; a viewer is refused. */
public class ValidatePlanAmount {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid PlanAmountRequest request, Out<ValidPlanAmount> body)
            throws InvalidPlanException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId.trim(), request.user().trim());
        BigDecimal amount;
        try {
            amount = ClaimAmount.parse(request.amount());
        } catch (InvalidClaimException e) {
            throw new InvalidPlanException(e.getMessage());
        }
        body.set(new ValidPlanAmount(request.user().trim(), amount));
    }
}
