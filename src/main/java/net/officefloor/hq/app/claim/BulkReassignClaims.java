package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Move the selected claims to one person together. Each is moved in list order — people in their
 * list positions, a person's claims newest first — by the rules of moving one claim (who may, which statuses,
 * closed periods, retirement, renumbering), with the same CLAIM_REASSIGNED and rollup lines; each that cannot move
 * is left as it is and counted as refused.
 */
public class BulkReassignClaims {
    public void reassign(@PathVariable("sheetId") String sheetId, @RequestBody BulkReassignRequest request,
            ClaimRepository claims, PeriodRepository periods, PersonRepository people, SettingRepository settings,
            Audit audit, Rollup rollup, ObjectResponse<BulkReassignResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        Long toId = request == null ? null : request.personId();
        List<ClaimResponse> selected = new ArrayList<>();
        int refused = BulkOpenClaims.inListOrder(id, request == null ? null : request.claimIds(), claims, selected);
        int reassigned = 0;
        for (ClaimResponse c : selected) {
            try {
                settings.refuseViewer(id, by);
                ReassignClaim.apply(id, by, c.id(), toId, false, claims, periods, people, settings, audit, rollup);
                reassigned++;
            } catch (InvalidSheetException e) {
                refused++;
            }
        }
        response.send(new BulkReassignResponse(reassigned, refused));
    }
}
