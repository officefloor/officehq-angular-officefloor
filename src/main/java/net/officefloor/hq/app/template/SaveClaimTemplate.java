package net.officefloor.hq.app.template;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Save a claim template (name trimmed). A blank name, or an amount or note the claim form would refuse, is
 * refused; a template names no claim it corrects, so a negative amount is refused too. Saving a name again
 * replaces that template.
 */
public class SaveClaimTemplate {
    public void save(@PathVariable("sheetId") String sheetId, @RequestBody ClaimTemplateRequest request,
            SheetRepository sheets, SettingRepository settings, ClaimTemplateRepository templates, Audit audit,
            ObjectResponse<ClaimTemplatesResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) throw new InvalidSheetException("Enter a template name.");
        if (name.length() > 200) throw new InvalidSheetException("The template name is too long.");
        ClaimRequest claim = new ClaimRequest(by, null, request.amount(), "", request.note());
        BigDecimal amount = ClaimFields.amount(claim);
        if (amount.signum() < 0)
            throw new InvalidSheetException("A negative amount is a correction: a template cannot hold one.");
        String note = ClaimFields.note(claim);
        templates.save(id, name, amount, note);
        audit.record("TEMPLATE_SAVED sheet=" + id + " by=" + by + " name=" + name
                + " amount=" + amount.toPlainString() + " note=" + note);
        response.send(new ClaimTemplatesResponse(templates.list(id)));
    }
}
