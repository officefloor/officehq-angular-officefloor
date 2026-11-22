package net.officefloor.hq.app.period;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a request to close a period on a sheet that exists. */
public class ValidatePeriodClose {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @RequestBody PeriodCloseRequest request, SheetRepository sheets, Out<PeriodClose> out)
            throws InvalidPeriodException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPeriodException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPeriodException("Sign in first");
        }
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            throw new InvalidPeriodException("A period name is required");
        }
        out.set(new PeriodClose(id, request.user().trim(), n));
    }
}
