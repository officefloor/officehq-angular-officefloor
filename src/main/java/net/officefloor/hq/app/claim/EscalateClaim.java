package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/**
 * Escalates the claim just reminded when the sheet has an escalation gap and the claim's previous reminder (the
 * loaded claim, as it was before this reminder) was at least that many days before the sheet's today: marks it
 * escalated and writes ESCALATE naming the claim — once per claim ever. The reminded claim goes on.
 */
public class EscalateClaim {
    public Claim escalate(@Parameter Claim reminded, @Val Claim before, SettingsRepository settings,
            ClaimRepository repository, HttpServletRequest request, PersonRepository people, Audit audit) {
        Integer gap = settings.escalateAfter(reminded.sheetId());
        LocalDate previous = before.remindedOn();
        LocalDate today = reminded.remindedOn();
        if (gap == null || previous == null || today == null) return reminded;
        if (ChronoUnit.DAYS.between(previous, today) < gap) return reminded;
        if (repository.markEscalated(reminded.id())) {
            ClaimAudit.record(audit, "ESCALATE", reminded, AuditLine.user(request), people);
        }
        return reminded;
    }
}
