package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplySheetToday {
    public void apply(@PathVariable("sheetId") String sheetId, @Val LocalDate today,
            @Val SheetTodayRequest request, SheetRepository repository, Rollup rollup, Out<SheetResponse> sheet) throws SheetNotFoundException {
        String id = sheetId.trim();
        Rollup.Snapshot before = rollup.take(id);
        if (!repository.setToday(id, today)) {
            throw new SheetNotFoundException(id);
        }
        rollup.record(id, request.user().trim(), before);
        sheet.set(new SheetResponse(id, today.toString()));
    }
}
