package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a crew before anything is written: a signed-in user, a loaded sheet, a name that is
 * not blank (surrounding spaces removed) and not already a crew on the sheet, and a lead who is a person
 * on the sheet. Publishes the checked crew.
 */
public class ValidateCrew {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody CrewRequest request,
            SettingRepository settings, CrewRepository repository, Out<ValidCrew> crew) throws InvalidCrewException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidCrewException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidCrewException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidCrewException::new);
        if (name.isEmpty()) {
            throw new InvalidCrewException("Enter a crew name.");
        }
        if (name.length() > 200) {
            throw new InvalidCrewException("Keep the crew name to 200 characters.");
        }
        if (repository.exists(id, name)) {
            throw new InvalidCrewException("There is already a crew with that name.");
        }
        if (repository.poolExists(id, name)) {
            throw new InvalidCrewException("There is already a pool with that name.");
        }
        Long leadId = request.leadId();
        String leadName = leadId == null ? null : repository.personName(id, leadId);
        if (leadName == null) {
            throw new InvalidCrewException("Choose a lead from the people on this sheet.");
        }
        crew.set(new ValidCrew(by, id, name, leadId, leadName));
    }
}
