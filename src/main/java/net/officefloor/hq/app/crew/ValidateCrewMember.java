package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a crew member before anything is written: a signed-in user, a loaded sheet, a crew on
 * it and a person on it who is neither the crew's lead nor in the crew already. Publishes the checked member.
 */
public class ValidateCrewMember {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("crewId") String crewId,
            @RequestBody CrewMemberRequest request, SettingRepository settings, CrewRepository repository,
            Out<ValidCrewMember> member) throws InvalidCrewException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidCrewException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidCrewException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidCrewException::new);
        long crew;
        try {
            crew = Long.parseLong(crewId == null ? "" : crewId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidCrewException("No such crew on this sheet.");
        }
        CrewRepository.Crew found = repository.crew(id, crew);
        if (found == null) {
            throw new InvalidCrewException("No such crew on this sheet.");
        }
        Long personId = request.personId();
        String personName = personId == null ? null : repository.personName(id, personId);
        if (personName == null) {
            throw new InvalidCrewException("Choose a person on this sheet.");
        }
        if (found.leadId() == personId) {
            throw new InvalidCrewException(personName + " leads this crew.");
        }
        if (repository.isMember(crew, personId)) {
            throw new InvalidCrewException(personName + " is already in this crew.");
        }
        member.set(new ValidCrewMember(by, id, crew, found.name(), personId, personName));
    }
}
