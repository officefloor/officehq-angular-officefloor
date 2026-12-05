package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.WatchRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Settles each selected claim in list order (people in the order they were added, newest claim first within a
 * person), exactly as settling it alone would — fixing its due (or moving it to PENDING above a clerk's limit)
 * and auditing CLAIM_SETTLED / CLAIM_PENDING then what it moved (ROLLUP, TOTALS). A claim that goes to PENDING
 * counts as settled. A bulk settle that settles at least one claim is a batch, numbered 1, 2, ... on the sheet in
 * the order the batches happen; each claim it settles records that number. A selected claim that cannot be settled (not on the sheet, dated in a closed period, or a
 * status / user that does not allow it) is left as it is and counted as refused.
 */
public class SettleSelectedClaims {
    public BulkSettleResponse settle(@Val BulkOpenRequest body, @PathVariable("sheetId") String sheetId,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, RateRepository rates,
            Rollup rollup, Audit audit, HttpServletRequest request, SheetRepository sheets,
            SettingsRepository settings, ClaimLog log, WatchRepository watches) {
        String sheet = sheetId.trim();
        String user = AuditLine.user(request);
        Set<Long> selected = new HashSet<>();
        int refused = 0;
        for (String raw : body.ids()) {
            try {
                if (!selected.add(Long.parseLong(raw == null ? "" : raw.trim()))) continue;
            } catch (NumberFormatException e) {
                refused++;
            }
        }
        if (settings.isViewer(sheet, user) || sheets.isArchived(sheet)) {
            return new BulkSettleResponse(0, refused + selected.size()); // a viewer, or an archived sheet, changes nothing: every selected claim refused
        }
        List<Claim> all = claims.list(sheet);
        int settled = 0;
        int found = 0;
        Integer batch = null;
        for (Person p : people.list(sheet)) {
            for (Claim listed : all) {
                if (listed.personId() != p.id() || !selected.contains(listed.id())) continue;
                found++;
                Claim c = claims.find(sheet, listed.id());
                if (c == null) {
                    refused++;
                    continue;
                }
                try {
                    ClosedPeriodGuard.check(sheet, c.dueBy(), periods);
                    Figures before = rollup.figures(sheet);
                    Claim now = SettleClaim.settle(c, user, claims, people, rates, settings, sheets);
                    log.record(now, user);
                    if (now.status() == ClaimStatus.PENDING) {
                        ClaimAudit.record(audit, "CLAIM_PENDING", now, user, people);
                    } else {
                        ClaimAudit.record(audit, "CLAIM_SETTLED", now, user, people,
                                "due=" + (now.settledDueCents() == null ? "n/a" : Claim.money(now.settledDueCents())));
                        WatcherNotices.notify(audit, watches, people, now, user);
                    }
                    rollup.record(sheet, user, before);
                    if (batch == null) batch = claims.nextSettleBatch(sheet);
                    claims.setSettleBatch(sheet, now.id(), batch);
                    settled++;
                } catch (ClaimInClosedPeriodException | InvalidClaimStatusException e) {
                    refused++;
                }
            }
        }
        refused += selected.size() - found;
        return new BulkSettleResponse(settled, refused);
    }
}
