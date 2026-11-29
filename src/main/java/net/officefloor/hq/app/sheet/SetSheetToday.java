package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Changes the sheet's today. A missing or malformed date is refused and changes nothing. */
public class SetSheetToday {
    public void set(@PathVariable("sheetId") String sheetId, @RequestBody SetTodayRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            SheetRepository repository, net.officefloor.hq.app.Rollup rollup, Out<SheetResponse> sheet) throws InvalidSheetException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidSheetException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String date = request == null || request.today() == null ? "" : request.today().trim();
        if (id.isEmpty() || id.length() > 200) {
            throw new InvalidSheetException("Enter a sheet id");
        }
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSheetException("Sign in first");
        }
        LocalDate today;
        try {
            today = LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetException("Enter today's date as yyyy-mm-dd");
        }
        if (!repository.setToday(id, today)) {
            throw new InvalidSheetException("Load the sheet first");
        }
        rollup.record(id, by);
        sheet.set(new SheetResponse(id, today.toString()));
    }
}
