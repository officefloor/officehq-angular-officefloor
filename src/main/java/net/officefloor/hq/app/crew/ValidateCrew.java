package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a crew: a name, trimmed, not blank and not already on the sheet, and a lead of the sheet's people. */
public class ValidateCrew {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody CrewRequest request, SettingsRepository settings,
            SheetRepository sheets, CrewRepository crews, Out<CrewChange> out) throws InvalidCrewException {
        String id = CrewRules.sheet(sheetId, request == null ? null : request.user(), settings, sheets);
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidCrewException("A crew needs a name");
        }
        if (name.length() > 200) {
            throw new InvalidCrewException("A crew name is at most 200 characters");
        }
        if (crews.exists(id, name)) {
            throw new InvalidCrewException("There is already a crew " + name);
        }
        if (crews.poolExists(id, name)) {
            throw new InvalidCrewException("There is already a pool " + name);
        }
        long lead = CrewRules.person(id, request.leadId(), crews);
        out.set(new CrewChange(id, request.user().trim(), name, lead, crews.personName(id, lead).orElse("")));
    }
}
