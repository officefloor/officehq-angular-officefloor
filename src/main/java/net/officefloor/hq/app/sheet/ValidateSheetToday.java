package net.officefloor.hq.app.sheet;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateSheetToday {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid SheetTodayRequest request, Out<SheetTodayRequest> body,
            Out<LocalDate> today) throws InvalidTodayException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        // the permission matrix: the roles that may change the sheet's today (anyone but a viewer unless set)
        String user = request.user() == null ? "" : request.user().trim();
        if (!viewerSettings.allowed(sheetId.trim(), "today", user)) {
            throw InvalidTodayException.notAllowed(viewerSettings.roleOf(sheetId.trim(), user));
        }
        String value = request.today() == null ? "" : request.today().trim();
        try {
            today.set(LocalDate.parse(value, ISO));
        } catch (DateTimeParseException e) {
            throw new InvalidTodayException(value);
        }
        body.set(request);
    }
}
