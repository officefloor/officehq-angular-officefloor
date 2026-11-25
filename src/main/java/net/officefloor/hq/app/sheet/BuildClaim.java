package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Adds the validated claim to a person of the sheet (a blank date takes the sheet's today) and publishes the sheet. */
public class BuildClaim {
    public void build(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidClaim claim, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        LocalDate today = repository.today(id);
        if (today == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.addClaim(id, pid, claim.amount(), claim.date() == null ? today : claim.date(), claim.note());
        sheet.set(repository.find(id));
    }
}
