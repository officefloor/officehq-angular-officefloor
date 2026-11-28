package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Open the selected claims together. Each is opened (and numbered) in list order — people in their
 * list positions, a person's claims newest first — exactly as opening it alone would; each that cannot
 * be opened is left as it is and counted as refused.
 */
public class BulkOpenClaims {
    public void open(@PathVariable("sheetId") String sheetId, @RequestBody BulkOpenRequest request,
            ClaimRepository claims, PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup,
            WatchRepository watches, ObjectResponse<BulkOpenResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        List<Long> ids = request == null ? null : request.claimIds();
        List<ClaimResponse> selected = new ArrayList<>();
        int missing = inListOrder(id, ids, claims, selected);
        int opened = 0;
        int refused = missing;
        for (ClaimResponse c : selected) {
            try {
                ChangeClaimStatus.apply(id, by, c.id(), "open", claims, periods, settings, audit, rollup, watches);
                opened++;
            } catch (InvalidSheetException e) {
                refused++;
            }
        }
        response.send(new BulkOpenResponse(opened, refused));
    }

    /**
     * Collect the selected claims (each once) into {@code selected} in list order — people by their
     * list positions, then a person's claims newest first; returns how many ids named no claim.
     */
    static int inListOrder(String id, List<Long> claimIds, ClaimRepository claims, List<ClaimResponse> selected) {
        Set<Long> wanted = new LinkedHashSet<>();
        if (claimIds != null)
            for (Long cid : claimIds) if (cid != null) wanted.add(cid);
        int missing = 0;
        for (Long cid : wanted) {
            ClaimResponse c = claims.find(id, cid);
            if (c == null) missing++;
            else selected.add(c);
        }
        java.util.Map<Long, Integer> place = new java.util.HashMap<>();
        List<ClaimResponse> listed = claims.list(id);
        for (int i = 0; i < listed.size(); i++) place.put(listed.get(i).id(), i);
        java.util.Map<Long, Integer> personPlace = claims.personPlaces(id);
        selected.sort(Comparator.comparingInt((ClaimResponse c) -> personPlace.getOrDefault(c.personId(), Integer.MAX_VALUE))
                .thenComparingLong(ClaimResponse::personId)
                .thenComparingInt(c -> place.getOrDefault(c.id(), Integer.MAX_VALUE)));
        return missing;
    }
}
