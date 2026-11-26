package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds the validated crew to the sheet (creating the sheet when never loaded) and publishes the sheet; refused when
 * the sheet already has a crew or a pool of that name or the lead is not a person of the sheet. The sheet's row is locked first.
 */
public class ApplyCrew {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidCrew crew,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidCrewException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        if (repository.crewId(id, crew.name()) != null) {
            throw new InvalidCrewException(crew.name() + " is already a crew");
        }
        if (repository.poolId(id, crew.name()) != null) {
            throw new InvalidCrewException(crew.name() + " is already a pool");
        }
        if (!repository.personExists(id, crew.leadId())) {
            throw new InvalidCrewException("No such person on this sheet");
        }
        repository.addCrew(id, crew.name(), crew.leadId());
        audit.crewAdded(id, user, crew.name(), repository.personName(id, crew.leadId()));
        sheet.set(repository.find(id));
    }
}
