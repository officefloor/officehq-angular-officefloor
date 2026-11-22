package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.PersonChange;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.person.PersonRules;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a quick-add with the person form's rules (the name, the sheet's default grade) and the claim form's rules (the amount; the sheet's today, an empty note). */
public class ValidateQuickClaim {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody QuickClaimRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<QuickClaimChange> out) throws InvalidClaimException {
        QuickClaimRequest r = request == null ? new QuickClaimRequest(null, null, null) : request;
        PersonChange person;
        try {
            person = PersonRules.check(sheetId, new PersonRequest(r.user(), r.name(), settings.defaultGrade(sheetId), null, null, null, null, null), sheets);
        } catch (InvalidPersonException e) {
            throw new InvalidClaimException(e.getMessage());
        }
        ClaimChange claim = ClaimRules.check(sheetId, new ClaimRequest(r.user(), r.amount(), "", "", "", "", ""), sheets);
        if (settings.isViewer(sheetId, request == null ? null : request.user())) {
            throw new InvalidClaimException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidClaimException(SettingsRepository.ARCHIVED_REFUSED);
        }
        out.set(new QuickClaimChange(person.name(), claim));
    }
}
