package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Checks every pasted line's person (by name or alias) and period on the sheet before storing any; then adds each
 *  line's amount to that person's opening balance for the period, in order, writing OPENING_SET, and publishes the
 *  sheet and how many lines went through. */
public class ApplyImportOpenings {
    private record Planned(long personId, String name, String period, java.math.BigDecimal amount) {
    }

    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidOpenings openings,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<ImportOpeningsResult> result) throws InvalidSheetIdException, InvalidOpeningException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        List<SheetRepository.StoredPeriod> periods = repository.periods(id);
        List<Planned> planned = new ArrayList<>();
        int n = 0;
        for (PastedOpening line : openings.lines()) {
            n++;
            String where = "Line " + n + ": ";
            Long pid = repository.personIdByName(id, line.name());
            if (pid == null) {
                throw new InvalidOpeningException(where + "No person named " + line.name() + " on this sheet");
            }
            SheetRepository.StoredPeriod period = periods.stream().filter(p -> p.name().equalsIgnoreCase(line.period())).findFirst()
                    .orElse(null);
            if (period == null) {
                throw new InvalidOpeningException(where + "No period " + line.period() + " on this sheet");
            }
            planned.add(new Planned(pid, repository.personName(id, pid), period.name(), line.amount()));
        }
        for (Planned p : planned) {
            repository.addOpening(id, p.personId(), p.period(), p.amount());
            audit.openingSet(id, user, p.name(), p.period(), p.amount());
        }
        result.set(new ImportOpeningsResult(repository.find(id), planned.size()));
    }
}
