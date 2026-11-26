package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds a person of the sheet to one of its crews and publishes the sheet. Refused for a crew or person not on the
 * sheet, the crew's lead, or a person already in the crew. The sheet's row is locked first.
 */
public class ApplyCrewMember {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidCrewMember member,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidCrewException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        Long crewId = repository.crewId(id, member.crew());
        if (crewId == null) {
            throw new InvalidCrewException("No such crew on this sheet");
        }
        if (!repository.personExists(id, member.personId())) {
            throw new InvalidCrewException("No such person on this sheet");
        }
        if (Long.valueOf(member.personId()).equals(repository.crewLead(crewId))) {
            throw new InvalidCrewException("This person leads the crew");
        }
        if (repository.isCrewMember(crewId, member.personId())) {
            throw new InvalidCrewException("This person is already in the crew");
        }
        repository.addCrewMember(id, crewId, member.personId());
        audit.crewMemberAdded(id, user, member.crew(), repository.personName(id, member.personId()));
        sheet.set(repository.find(id));
    }
}
