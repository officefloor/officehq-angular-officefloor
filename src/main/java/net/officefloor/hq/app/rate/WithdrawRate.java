package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Withdraws a grade's rate from a from-date (steward only): the newest version is removed and the version before it,
 * when there is one, applies again; with none before it the rate is gone. Audits RATE_WITHDRAWN (with from= when it
 * has a from-date); the withdrawn rate goes on. Refused, changing nothing, for anyone but a steward, or when the grade
 * has no rate from that date.
 */
public class WithdrawRate {
    public Rate withdraw(@PathVariable("grade") String grade, @RequestBody RateWithdrawRequest body, @Val Sheet sheet,
            SettingsRepository settings, RateRepository repository, HttpServletRequest request, Audit audit)
            throws InvalidRateException {
        String user = AuditLine.user(request);
        if (!"steward".equals(settings.role(sheet.id(), user))) {
            throw new InvalidRateException("Only a steward can withdraw a rate.");
        }
        String fromText = body == null || body.from() == null ? "" : body.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty() && !"start".equals(fromText)) {
            try {
                if (!fromText.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", fromText, 0);
                from = LocalDate.parse(fromText);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be a date (yyyy-mm-dd), or blank.");
            }
        }
        String g = grade == null ? "" : grade.trim();
        Rate withdrawn = repository.withdraw(sheet.id(), g, from);
        if (withdrawn == null) {
            throw new InvalidRateException("The grade has no rate from that date to withdraw.");
        }
        java.util.List<String> fields = new java.util.ArrayList<>(java.util.List.of("grade=" + withdrawn.grade()));
        if (withdrawn.from() != null) fields.add("from=" + withdrawn.from());
        audit.record(AuditLine.of("RATE_WITHDRAWN", sheet.id(), user, fields.toArray(String[]::new)));
        return withdrawn;
    }
}
