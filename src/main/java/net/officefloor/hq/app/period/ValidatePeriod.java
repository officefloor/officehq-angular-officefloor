package net.officefloor.hq.app.period;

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

public class ValidatePeriod {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final int MAX_NAME = 200;

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid PeriodRequest request, Out<ValidPeriod> body)
            throws InvalidPeriodException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPeriodException("A period needs a name.");
        }
        if (name.length() > MAX_NAME) {
            throw new InvalidPeriodException("The period name must be at most " + MAX_NAME + " characters.");
        }
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (to.isBefore(from)) {
            throw new InvalidPeriodException("The to-date must be on or after the from-date.");
        }
        Integer cap = null;
        String capText = request.cap() == null ? "" : request.cap().trim();
        if (!capText.isEmpty()) {
            if (!capText.matches("\\d{1,9}") || Integer.parseInt(capText) < 1) {
                throw new InvalidPeriodException("The cap must be a whole number of at least 1, or blank for none.");
            }
            cap = Integer.parseInt(capText);
        }
        body.set(new ValidPeriod(request.user().trim(), name, from, to, cap));
    }

    private static LocalDate date(String text, String which) throws InvalidPeriodException {
        String t = text == null ? "" : text.trim();
        try {
            return LocalDate.parse(t, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("The " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
