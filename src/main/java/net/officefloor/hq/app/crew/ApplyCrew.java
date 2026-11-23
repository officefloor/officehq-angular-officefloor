package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add the crew to the sheet; a lead not on the sheet, or a name the sheet already has, is refused. */
public class ApplyCrew {

    public void apply(@Val NewCrew crew, @Val Sheet sheet, PersonRepository people, SheetRepository sheets,
            Out<AddedCrew> added) throws InvalidCrewException {
        Person lead = people.findByIdAndSheetId(crew.leadId(), sheet.getId())
                .orElseThrow(() -> new InvalidCrewException("That lead is not on this sheet."));
        if (sheet.hasPool(crew.name())) {
            throw new InvalidCrewException("There is already a pool named \"" + crew.name() + "\".");
        }
        if (!sheet.addCrew(crew.name(), lead.getId())) {
            throw new InvalidCrewException("There is already a crew named \"" + crew.name() + "\".");
        }
        sheets.saveAndFlush(sheet); // one added at once by another user fails here, before anything is audited
        added.set(new AddedCrew(crew.name(), lead.getName()));
    }
}
