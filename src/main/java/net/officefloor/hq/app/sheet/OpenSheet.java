package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class OpenSheet {
    public void open(@PathVariable("sheetId") String sheetId, @Val SheetLoadRequest request,
            SheetRepository repository, Out<SheetResponse> sheet) {
        String id = sheetId.trim();
        repository.ensure(id, request.user().trim());
        sheet.set(new SheetResponse(id));
    }
}
