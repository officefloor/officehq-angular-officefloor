package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a pool (name trimmed) to the sheet. A blank name, or one already a pool on the sheet (a crew is a pool too), is refused and nothing
 * changes. Writes POOL_ADDED name=.
 */
public class AddPool {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody PoolRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A pool name is required.");
        }
        if (name.length() > 200) {
            throw new InvalidSheetException("A pool name must be at most 200 characters.");
        }
        if (store.crewLead(id, name) != null) {
            throw new InvalidSheetException("\"" + name + "\" is a crew, and so already a pool.");
        }
        if (!store.addPool(id, name)) {
            throw new InvalidSheetException("\"" + name + "\" is already a pool.");
        }
        audit.record(AuditLines.line("POOL_ADDED", id, user, "name=" + name));
        sheet.set(SheetResponse.of(id, store));
    }
}
