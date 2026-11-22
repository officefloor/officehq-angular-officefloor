package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and check pasted lines of name,period,amount: a person on the sheet (by name or alias), a period on the sheet
 * and an amount of two decimals, 0.00 or more. Blank lines are skipped; a paste with no line is refused.
 */
public class ValidateImportOpenings {
    private static final Pattern AMOUNT = Pattern.compile("^\\d{1,13}\\.\\d{2}$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ImportOpeningsRequest request,
            SettingsRepository settings, SheetRepository sheets, PersonRepository people, PeriodRepository periods,
            Out<ImportOpeningsChange> out) throws InvalidPeriodException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPeriodException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPeriodException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidPeriodException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidPeriodException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String text = request.text() == null ? "" : request.text();
        String[] raw = text.split("\\r?\\n|\\r", -1);
        List<ImportOpeningsChange.Line> lines = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].isBlank()) {
                continue;
            }
            String prefix = "Line " + (i + 1) + ": ";
            String[] f = raw[i].split(",", -1);
            if (f.length != 3) {
                throw new InvalidPeriodException(prefix + "give name,period,amount");
            }
            String name = f[0].trim();
            if (name.isEmpty()) {
                throw new InvalidPeriodException(prefix + "a name is required");
            }
            Person person = people.findByNameOrAlias(id, name)
                    .orElseThrow(() -> new InvalidPeriodException(prefix + name + " is not on the sheet"));
            String periodName = f[1].trim();
            Period period = periods.find(id, periodName)
                    .orElseThrow(() -> new InvalidPeriodException(prefix + "the period " + periodName + " is not on the sheet"));
            String amount = f[2].trim();
            if (!AMOUNT.matcher(amount).matches()) {
                throw new InvalidPeriodException(prefix + "the amount must have two decimals and be 0.00 or more");
            }
            lines.add(new ImportOpeningsChange.Line(person, period.name(), new BigDecimal(amount)));
        }
        if (lines.isEmpty()) {
            throw new InvalidPeriodException("Paste at least one line of name,period,amount");
        }
        out.set(new ImportOpeningsChange(id, request.user().trim(), List.copyOf(lines)));
    }
}
