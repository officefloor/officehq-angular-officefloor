package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Save a claim template (name trimmed, amount, note). A blank name, or an amount or note the claim form would
 * refuse (a negative amount needs a corrected claim, so is refused), is refused and nothing changes. Saving a name
 * again replaces that template. Writes TEMPLATE_SAVED name= amount= note=.
 */
public class SaveTemplate {
    public void save(@PathVariable("sheetId") String sheetId, @RequestBody TemplateRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty()) {
            throw new InvalidSheetException("A template name is required.");
        }
        if (name.length() > 200) {
            throw new InvalidSheetException("A template name must be at most 200 characters.");
        }
        ClaimRequest claim = new ClaimRequest(request.amount(), "", request.note(), "", null, null);
        BigDecimal amount = Claims.amount(claim);
        if (amount.signum() < 0) {
            throw new InvalidSheetException("A correction must name, by number, the settled claim it corrects.");
        }
        String note = Claims.note(claim);
        store.ensure(id);
        store.saveTemplate(id, name, amount, note);
        audit.record(AuditLines.line("TEMPLATE_SAVED", id, user, "name=" + name,
                "amount=" + amount.toPlainString(), "note=" + note));
        sheet.set(SheetResponse.of(id, store));
    }
}
