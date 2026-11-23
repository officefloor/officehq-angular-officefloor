package net.officefloor.hq.app.crew;

import java.util.Objects;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Crew;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the person to the crew; a crew or person not on the sheet, the crew's lead, or a person already
 *  in the crew, is refused. */
public class ApplyCrewMember {

    public void apply(@Val NewCrewMember member, @Val Sheet sheet, PersonRepository people, SheetRepository sheets,
            Out<AddedCrewMember> added) throws InvalidCrewException {
        Crew crew = sheet.crew(member.crew());
        if (crew == null) {
            throw new InvalidCrewException("There is no crew named \"" + member.crew() + "\".");
        }
        Person person = people.findByIdAndSheetId(member.personId(), sheet.getId())
                .orElseThrow(() -> new InvalidCrewException("That person is not on this sheet."));
        if (Objects.equals(crew.getLeadId(), person.getId())) {
            throw new InvalidCrewException(person.getName() + " leads crew \"" + crew.getName() + "\".");
        }
        if (sheet.crewMembers(crew.getName()).stream().anyMatch(m -> Objects.equals(m.getPersonId(), person.getId()))) {
            throw new InvalidCrewException(person.getName() + " is already in crew \"" + crew.getName() + "\".");
        }
        sheet.addCrewMember(crew.getName(), person.getId());
        sheets.saveAndFlush(sheet); // one added at once by another user fails here, before anything is audited
        added.set(new AddedCrewMember(crew.getName(), person.getName()));
    }
}
