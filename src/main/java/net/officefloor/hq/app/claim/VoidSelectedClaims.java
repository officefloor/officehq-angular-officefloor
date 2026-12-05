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
import net.officefloor.hq.app.voidreason.VoidReasonRepository;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Voids each selected claim in list order (people in list position order, newest claim first within a person),
 * exactly as voiding it alone would — auditing CLAIM_VOIDED then what it moved (ROLLUP, TOTALS). A selected claim
 * that cannot be voided (not on the sheet, due in a closed period, a role, status, settlement age or missing void
 * reason that does not allow it) is left as it is and counted as refused.
 */
public class VoidSelectedClaims {
    public BulkVoidResponse voidAll(@Val ValidBulkVoid body, @PathVariable("sheetId") String sheetId,
            ClaimRepository claims, PersonRepository people, PeriodRepository periods, Rollup rollup, Audit audit,
            HttpServletRequest request, SheetRepository sheets, SettingsRepository settings,
            VoidReasonRepository reasons, ClaimLog log) {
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
            return new BulkVoidResponse(0, refused + selected.size());
        }
        List<Claim> all = claims.list(sheet);
        VoidClaim voider = new VoidClaim();
        RecordClaimVoided recorder = new RecordClaimVoided();
        int voided = 0;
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
                    VoidedClaim done = voider.apply(c, body.reason(), reasons, claims, settings, sheets, log,
                            request);
                    recorder.record(done, request, log, people, audit);
                    rollup.record(sheet, user, before);
                    voided++;
                } catch (ClaimInClosedPeriodException | InvalidClaimStatusException e) {
                    refused++;
                }
            }
        }
        refused += selected.size() - found;
        return new BulkVoidResponse(voided, refused);
    }
}
