package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Add a DRAFT claim to a person with the named template's amount and note as they are now, dated as a claim with
 * no date, by every rule of the claim form (see {@link AddClaim}). An unknown template is refused.
 */
public class AddTemplateClaim {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TemplateClaimRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        String name = request == null || request.template() == null ? "" : request.template().strip();
        TemplateResponse t = name.isEmpty() ? null : store.template(id, name);
        if (t == null) {
            throw new InvalidSheetException("No such template on this sheet.");
        }
        new AddClaim().add(sheetId, personId, new ClaimRequest(t.amount(), "", t.note(), "", null, null), user,
                store, audit, sheet);
    }
}
