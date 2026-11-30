package net.officefloor.hq.app.sheet;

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

    public void validate(@RequestBody @Valid SheetTodayRequest request, Out<SheetTodayRequest> body,
            Out<LocalDate> today) throws InvalidTodayException {
        String value = request.today() == null ? "" : request.today().trim();
        try {
            today.set(LocalDate.parse(value, ISO));
        } catch (DateTimeParseException e) {
            throw new InvalidTodayException(value);
        }
        body.set(request);
    }
}
