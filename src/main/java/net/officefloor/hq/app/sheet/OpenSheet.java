package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.hq.app.asof.AsOfView;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

public class OpenSheet {
    public void open(@PathVariable("sheetId") String sheetId, @Val SheetLoadRequest request,
            SheetRepository repository, @RequestParam(name = AsOfView.PARAM, required = false) String asOf,
            AsOfView view, Out<SheetResponse> sheet) throws SheetNotFoundException {
        String id = sheetId.trim();
        repository.ensure(id, request.user().trim());
        // while the screen shows an as-of date, the sheet as it stood then, that date standing in for its today
        SheetResponse found = view.read(id, asOf, () -> repository.today(id)
                .map(today -> new SheetResponse(id, today.toString(), repository.archived(id), repository.lastBatch(id))).orElse(null));
        if (found == null) {
            throw new SheetNotFoundException(id);
        }
        sheet.set(found);
    }
}
