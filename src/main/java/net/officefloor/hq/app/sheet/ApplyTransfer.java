package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Transfers a person of the sheet to another sheet by id (a steward only; not a retired person, not to this sheet, not
 * to an archived sheet, not when their name or an alias is on another sheet of the other sheet's tree, and not when
 * their contact is already on the other sheet) and publishes this sheet. The person arrives on the other sheet with
 * their grades, terms, contact, aliases and claims (see {@link SheetRepository#transferPerson}) and leaves this sheet
 * entirely. When a person of the other sheet already has their name or an alias of theirs (as names are compared; their
 * name first, then their aliases in order), the arriving person is merged into that person exactly as a merge does
 * (see {@link SheetRepository#transferAndMergePerson}; refused when that person is retired), and their contact does
 * not matter. Each sheet writes PERSON_TRANSFERRED followed by its rollup lines; the other sheet writes PERSON_MERGED
 * after it when the person was merged.
 */
public class ApplyTransfer {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidTransfer transfer, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (repository.today(id) == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        sheet.set(PersonTransfer.transfer(repository, audit, id, pid, transfer.toSheet(), user));
    }
}
