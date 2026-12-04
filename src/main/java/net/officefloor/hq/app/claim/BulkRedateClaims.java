package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/bulk-redate: re-date each selected claim, in list order (people in
 * their list order, newest claim first within a person), exactly as the row's re-date does. Each that the
 * row's re-date would refuse (not a steward, a viewer or archived sheet, no such claim, not OPEN or PENDING,
 * dated in a closed period, a date after the person's retirement, a bad date) is left as it is and counted
 * as refused. Each re-dated claim is audited as a single re-date is.
 */
public class BulkRedateClaims {
    public void redate(@PathVariable("sheetId") String sheetId, @RequestBody BulkRedateRequest request,
            ClaimStore store, PeriodStore periods, PersonStore people, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<BulkRedateResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.ids() != null) {
            for (Long id : request.ids()) {
                if (id != null) ids.add(id);
            }
        }
        if (settings.isViewer(sheet, by) || settings.isArchived(sheet)
                || !SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            response.send(new BulkRedateResult(0, ids.size(), List.of()));
            return;
        }
        String raw = request.date() == null ? "" : request.date().trim();
        List<Claim> found = new ArrayList<>();
        int refused = 0;
        for (long id : ids) {
            Claim c = store.find(sheet, id);
            if (c == null) {
                refused++;
            } else {
                found.add(c);
            }
        }
        Map<Long, Integer> positions = people.positions(sheet);
        found.sort(Comparator.<Claim>comparingInt(c -> positions.getOrDefault(c.personId(), Integer.MAX_VALUE))
                .thenComparing(Comparator.comparingLong(Claim::listed).reversed()));
        List<Claim> redated = new ArrayList<>();
        for (Claim c : found) {
            try {
                redated.add(RedateClaim.redate(sheet, c.id(), raw, by, store, periods, people, audit, rollup));
            } catch (InvalidSheetRequestException e) {
                refused++;
            }
        }
        response.send(new BulkRedateResult(redated.size(), refused, redated));
    }
}
