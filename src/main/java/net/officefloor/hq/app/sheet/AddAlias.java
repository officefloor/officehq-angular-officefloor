package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add an alias to a person on the sheet. Refused, changing nothing, when the alias is blank, the person is not
 * on the sheet, or the alias equals (ignoring case and surrounding spaces) any name or alias on the sheet.
 */
public class AddAlias {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody AliasRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        long pid = Claims.id(personId, "No such person on this sheet.");
        String alias = request == null || request.alias() == null ? "" : request.alias().strip();
        if (alias.isEmpty()) {
            throw new InvalidSheetException("An alias is required.");
        }
        if (alias.length() > 500) {
            throw new InvalidSheetException("An alias must be at most 500 characters.");
        }
        store.ensure(id);
        store.addAlias(id, pid, alias);
        audit.record(AuditLines.line("PERSON_ALIAS_ADDED", id, user, "name=" + store.personName(id, pid),
                "alias=" + alias));
        sheet.set(SheetResponse.of(id, store));
    }
}
