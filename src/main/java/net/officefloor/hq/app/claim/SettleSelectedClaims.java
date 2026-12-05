package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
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
 * Settles each selected claim in list order (people in list position order, newest claim first within a
 * person), exactly as settling it alone would — fixing its due (or moving it to PENDING above a clerk's limit)
 * and auditing CLAIM_SETTLED / CLAIM_PENDING then what it moved (ROLLUP, TOTALS). A claim that goes to PENDING
 * counts as settled. A bulk settle that settles at least one claim is a batch, numbered 1, 2, ... on the sheet in
 * the order the batches happen; each claim it settles records that number. All or nothing: when any selected claim cannot be
 * settled (not on the sheet, dated in a closed period, or a status / user that does not allow it — going to
 * PENDING is not a refusal), none is settled, every one counts as refused and nothing is written. Otherwise,
 * after the claims' own lines, BATCH_SETTLED batch=&lt;n&gt; count=&lt;claims&gt; total=&lt;frozen dues of those SETTLED&gt;
 * is audited.
 */
public class SettleSelectedClaims {
    public BulkSettleResponse settle(@Val BulkOpenRequest body, @PathVariable("sheetId") String sheetId,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, RateRepository rates,
            Rollup rollup, Audit audit, HttpServletRequest request, SheetRepository sheets,
            SettingsRepository settings, ClaimLog log, WatchRepository watches) throws InvalidClaimStatusException {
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
        int allRefused = refused + selected.size();
        if (refused > 0) {
            return new BulkSettleResponse(0, allRefused); // an id that is not a claim: all or nothing, so none settled
        }
        // First check every selected claim, in list order, writing nothing: one refusal refuses them all.
        List<Claim> all = claims.list(sheet);
        List<Claim> toSettle = new ArrayList<>();
        for (Person p : people.list(sheet)) {
            for (Claim listed : all) {
                if (listed.personId() != p.id() || !selected.contains(listed.id())) continue;
                Claim c = claims.find(sheet, listed.id());
                if (c == null) {
                    return new BulkSettleResponse(0, allRefused);
                }
                try {
                    ClosedPeriodGuard.check(sheet, c.dueBy(), periods);
                    SettleClaim.check(c, user, claims, people, rates, settings, sheets);
                } catch (ClaimInClosedPeriodException | InvalidClaimStatusException e) {
                    return new BulkSettleResponse(0, allRefused);
                }
                toSettle.add(c);
            }
        }
        if (toSettle.size() != selected.size()) {
            return new BulkSettleResponse(0, allRefused); // a selected claim not on the sheet
        }
        if (toSettle.isEmpty()) {
            return new BulkSettleResponse(0, 0);
        }
        int batch = claims.nextSettleBatch(sheet);
        long total = 0;
        for (Claim c : toSettle) {
            Figures before = rollup.figures(sheet);
            Claim now = SettleClaim.settle(c, user, claims, people, rates, settings, sheets, periods);
            log.record(now, user);
            if (now.status() == ClaimStatus.PENDING) {
                ClaimAudit.record(audit, "CLAIM_PENDING", now, user, people);
            } else {
                ClaimAudit.record(audit, "CLAIM_SETTLED", now, user, people,
                        "due=" + (now.settledDueCents() == null ? "n/a" : Claim.money(now.settledDueCents())));
                WatcherNotices.notify(audit, watches, people, now, user);
                if (now.settledDueCents() != null) total += now.settledDueCents();
            }
            rollup.record(sheet, user, before);
            claims.setSettleBatch(sheet, now.id(), batch);
        }
        audit.record(AuditLine.of("BATCH_SETTLED", sheet, user, "batch=" + batch, "count=" + toSettle.size(),
                "total=" + Claim.money(total)));
        return new BulkSettleResponse(toSettle.size(), 0);
    }
}
