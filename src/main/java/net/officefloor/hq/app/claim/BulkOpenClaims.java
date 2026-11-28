package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Open the selected claims together. Each is opened (and numbered) in list order — people in the
 * order added, a person's claims newest first — exactly as opening it alone would; each that cannot
 * be opened is left as it is and counted as refused.
 */
public class BulkOpenClaims {
    public void open(@PathVariable("sheetId") String sheetId, @RequestBody BulkOpenRequest request,
            ClaimRepository claims, PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<BulkOpenResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        Set<Long> wanted = new LinkedHashSet<>();
        if (request != null && request.claimIds() != null)
            for (Long cid : request.claimIds()) if (cid != null) wanted.add(cid);
        // List order: people by id (the order added), then a person's claims newest first.
        List<ClaimResponse> selected = new ArrayList<>();
        int missing = 0;
        for (Long cid : wanted) {
            ClaimResponse c = claims.find(id, cid);
            if (c == null) missing++;
            else selected.add(c);
        }
        selected.sort(Comparator.comparingLong(ClaimResponse::personId)
                .thenComparing(Comparator.comparingLong(ClaimResponse::id).reversed()));
        int opened = 0;
        int refused = missing;
        for (ClaimResponse c : selected) {
            try {
                ChangeClaimStatus.apply(id, by, c.id(), "open", claims, periods, settings, audit, rollup);
                opened++;
            } catch (InvalidSheetException e) {
                refused++;
            }
        }
        response.send(new BulkOpenResponse(opened, refused));
    }
}
