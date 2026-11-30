package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class ApplySheetToday {
    public void apply(@PathVariable("sheetId") String sheetId, @Val LocalDate today,
            SheetRepository repository, Out<SheetResponse> sheet) throws SheetNotFoundException {
        String id = sheetId.trim();
        if (!repository.setToday(id, today)) {
            throw new SheetNotFoundException(id);
        }
        sheet.set(new SheetResponse(id, today.toString()));
    }
}
