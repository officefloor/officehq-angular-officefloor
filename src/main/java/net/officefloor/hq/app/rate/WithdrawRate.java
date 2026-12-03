package net.officefloor.hq.app.rate;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Withdraw a rate's newest version (a steward only): the version before it, when there is one, applies again;
 * with none before it the rate is gone. Writes RATE_WITHDRAWN grade=<grade> [from=<date>] and the rollups it changed.
 */
public class WithdrawRate {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void withdraw(@PathVariable("sheetId") String sheetId, @RequestBody @Valid RateWithdrawRequest request,
            SettingsRepository settings, SheetRepository sheets, RateRepository rates, Audit audit, Rollup rollup,
            Out<RatesResponse> result) throws InvalidRateException, ViewerRefusedException, SheetNotFoundException {
        String id = sheetId.trim();
        String user = request.user().trim();
        Viewers.refuse(settings, id, user);
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        if (!SettingsRepository.STEWARD.equals(settings.roleOf(id, user))) {
            throw new InvalidRateException("Only a steward can withdraw a rate.");
        }
        String grade = request.grade() == null ? "" : request.grade().trim();
        String fromText = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty() && !"start".equals(fromText)) {
            try {
                from = LocalDate.parse(fromText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be a date (yyyy-mm-dd), or blank for from the start.");
            }
        }
        Rollup.Snapshot before = rollup.take(id);
        if (!rates.withdraw(id, grade, from)) {
            throw new InvalidRateException("Grade " + grade + " has no rate "
                    + (from == null ? "from the start" : "from " + from) + " to withdraw.");
        }
        List<String> fields = new ArrayList<>();
        fields.add("grade=" + grade);
        if (from != null) {
            fields.add("from=" + from);
        }
        audit.change("RATE_WITHDRAWN", id, user, fields.toArray(new String[0]));
        rollup.record(id, user, before);
        result.set(new RatesResponse(rates.list(id), rates.kept(id)));
    }
}
