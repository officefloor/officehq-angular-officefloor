package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/templates: save a claim template (name trimmed). A blank name, or an
 *  amount or note the claim form would refuse, is refused; a name saved again is replaced. Writes
 *  TEMPLATE_SAVED; returns the sheet's templates. */
public class SaveTemplate {
    public void save(@PathVariable("sheetId") String sheetId, @RequestBody TemplateRequest request,
            SheetStore sheets, SettingsStore settings, TemplateStore store, Audit audit,
            ObjectResponse<List<ClaimTemplate>> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String name = request == null || request.name() == null ? "" : request.name().trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        if (name.isEmpty()) throw new InvalidClaimException("Enter a template name.");
        if (name.length() > 200) throw new InvalidClaimException("A template name is at most 200 characters.");
        // The amount and note pass every check the claim form makes on its own fields.
        ClaimInput in = ClaimInput.of(new ClaimRequest(request.amount(), "", request.note(), user, "", "", ""), today);
        store.save(sheet, name, in.cents(), in.note(), user);
        audit.change("TEMPLATE_SAVED", sheet, user, "name=" + name, "amount=" + Claim.money(in.cents()),
                "note=" + in.note());
        response.send(store.list(sheet));
    }
}
