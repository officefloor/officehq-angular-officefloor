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
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Moves each selected claim to the chosen person in list order (people in the order they were added, newest claim
 * first within a person), exactly as moving it alone would — auditing CLAIM_REASSIGNED then what it moved (ROLLUP,
 * TOTALS). A selected claim that cannot be moved (not on the sheet, dated in a closed period, a status, user or
 * retirement that does not allow it) is left as it is and counted as refused.
 */
public class ReassignSelectedClaims {
    public BulkReassignResponse reassign(@Val BulkReassignRequest body, @PathVariable("sheetId") String sheetId,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, Rollup rollup, Audit audit,
            HttpServletRequest request, SheetRepository sheets, SettingsRepository settings) {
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
            return new BulkReassignResponse(0, refused + selected.size());
        }
        List<Claim> all = claims.list(sheet);
        int reassigned = 0;
        int found = 0;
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
                    Claim moved = ReassignClaim.move(c, body.personId(), user, claims, people, settings, sheets,
                            periods, true);
                    Person from = people.find(sheet, c.personId());
                    Person to = people.find(sheet, moved.personId());
                    ClaimAudit.record(audit, "CLAIM_REASSIGNED", moved, user, people,
                            "from=" + (from == null ? "" : from.name()), "to=" + (to == null ? "" : to.name()));
                    rollup.record(sheet, user, before);
                    reassigned++;
                } catch (ClaimInClosedPeriodException | InvalidClaimStatusException | InvalidClaimException
                        | ClaimAfterRetirementException e) {
                    refused++;
                }
            }
        }
        refused += selected.size() - found;
        return new BulkReassignResponse(reassigned, refused);
    }
}
