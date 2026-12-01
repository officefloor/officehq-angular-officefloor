package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class AddPeriod {
    public void add(@PathVariable("sheetId") String sheetId, @Val ValidPeriod request, SheetRepository sheets,
            PeriodRepository periods, Audit audit, Out<PeriodResponse> period)
            throws SheetNotFoundException, InvalidPeriodException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        periods.lockSheet(id);
        if (periods.nameTaken(id, request.name())) {
            throw new InvalidPeriodException("A period named " + request.name() + " is already on the sheet.");
        }
        String other = periods.overlapping(id, request.from(), request.to());
        if (other != null) {
            throw new InvalidPeriodException("The period overlaps period " + other + ".");
        }
        PeriodResponse added = periods.add(id, request.name(), request.from(), request.to(), request.cap());
        java.util.List<String> fields = new java.util.ArrayList<>(java.util.List.of("period=" + added.name(),
                "from=" + added.from(), "to=" + added.to()));
        if (added.cap() != null) {
            fields.add("cap=" + added.cap());
        }
        audit.change("PERIOD_ADDED", id, request.user(), fields.toArray(String[]::new));
        period.set(added);
    }
}
