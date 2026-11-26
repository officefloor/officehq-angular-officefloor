package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Gives a person of the sheet an alias and publishes the sheet. Aliases share the names' uniqueness: refused when the
 * alias equals, ignoring case, any name or alias on the sheet.
 */
public class ApplyAlias {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidAlias alias, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit,
            SheetRepository repository, Out<Sheet> sheet) throws InvalidSheetIdException, PersonNotFoundException,
            InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        long pid = Ids.parse(personId);
        if (pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        repository.lockSheet(id); // an alias and a name of the same text at once: one of them is refused
        if (repository.nameInUse(id, alias.alias(), null)) {
            throw new InvalidPersonException("That name or alias is already in use on this sheet");
        }
        if (repository.nameInTree(id, alias.alias(), null)) {
            throw new InvalidPersonException("That name or alias is already in use on a sheet of this sheet's tree");
        }
        try {
            repository.addAlias(id, pid, alias.alias());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException("That name or alias is already in use on this sheet");
        }
        audit.personAliasAdded(id, user, repository.personName(id, pid), alias.alias());
        sheet.set(repository.find(id));
    }
}
