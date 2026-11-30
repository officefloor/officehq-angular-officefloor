package net.officefloor.hq.app.claim;

import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaim {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    static final int NOTE_MAX = 2000;
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, @RequestBody @Valid ClaimRequest request, Out<ValidClaim> body)
            throws InvalidClaimException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        BigDecimal amount = ClaimAmount.parseSigned(request.amount());
        String corrects = ClaimAmount.corrects(request.corrects(), amount);
        String dateText = request.date() == null ? "" : request.date().trim();
        LocalDate date = null;
        if (!dateText.isEmpty()) {
            try {
                date = LocalDate.parse(dateText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidClaimException("The date must be a date (yyyy-mm-dd).");
            }
        }
        String note = request.note() == null ? "" : request.note().trim();
        if (note.length() > NOTE_MAX) {
            throw new InvalidClaimException("The note is too long.");
        }
        body.set(new ValidClaim(request.user().trim(), amount, date, note, corrects, ClaimRefs.ref(request.ref()),
                ClaimTags.tags(request.tags()), request.tags() != null));
    }
}
