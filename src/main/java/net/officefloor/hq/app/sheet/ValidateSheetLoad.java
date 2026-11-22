package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateSheetLoad {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SheetLoadRequest request,
            Out<SheetId> idOut, Out<SheetLoadRequest> body) throws InvalidSheetRequestException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty()) {
            throw new InvalidSheetRequestException("A sheet id is required");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidSheetRequestException("Sign in first");
        }
        idOut.set(new SheetId(id));
        body.set(new SheetLoadRequest(request.user().trim()));
    }
}
