package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Clones the sheet to another id (a steward only; the other sheet must never have been used) and publishes this
 * sheet, which is left as it was (see {@link SheetRepository#cloneSheet}). This sheet writes SHEET_CLONE_MADE; the
 * clone writes SHEET_CLONED followed by its rollup lines.
 */
public class ApplyClone {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidClone clone,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, CloneRefusedException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        String by = user == null ? "" : user.trim();
        if (!"steward".equals(repository.role(id, by))) {
            throw new CloneRefusedException("Only a steward may clone the sheet");
        }
        String to = clone.toSheet();
        if (to.equals(id) || repository.today(to) != null) {
            throw new CloneRefusedException("The sheet " + to + " is already in use");
        }
        try {
            repository.cloneSheet(id, to);
        } catch (DuplicateKeyException e) {
            throw new CloneRefusedException("The sheet " + to + " is already in use");
        }
        audit.sheetCloneMade(id, user, to);
        audit.sheetCloned(to, user, id);
        audit.rollup(to, user, null, repository.find(to));
        sheet.set(repository.find(id));
    }
}
