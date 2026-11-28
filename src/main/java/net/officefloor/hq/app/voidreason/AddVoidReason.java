package net.officefloor.hq.app.voidreason;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Add a void reason to the sheet's list (trimmed). A blank reason, or one already on the list, is refused.
 * While the list is not empty, voiding a claim needs a reason from it.
 */
public class AddVoidReason {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody VoidReasonRequest request,
            SheetRepository sheets, SettingRepository settings, VoidReasonRepository reasons, Audit audit,
            ObjectResponse<VoidReasonsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.refuseViewer(id, by);
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) throw new InvalidSheetException("Enter a void reason.");
        if (reason.length() > 200) throw new InvalidSheetException("The void reason is too long.");
        if (reasons.has(id, reason)) throw new InvalidSheetException("That void reason is already on the list.");
        reasons.add(id, reason);
        audit.record("VOID_REASON_ADDED sheet=" + id + " by=" + by + " reason=" + reason);
        response.send(new VoidReasonsResponse(reasons.list(id)));
    }
}
