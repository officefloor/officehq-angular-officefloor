package net.officefloor.hq.app.pool;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePoolMember {
    private static final Pattern SHARE = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");
    private static final BigDecimal MAX = new BigDecimal("100.00");

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings,
            @RequestBody @Valid PoolMemberRequest request, Out<ValidPoolMember> body)
            throws InvalidPoolException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        String pool = request.pool() == null ? "" : request.pool().trim();
        if (pool.isEmpty()) {
            throw new InvalidPoolException("Name the pool to add the member to.");
        }
        String memberPool = request.memberPool() == null ? "" : request.memberPool().trim();
        if (request.personId() == null && memberPool.isEmpty()) {
            throw new InvalidPoolException("Choose the person to add to the pool.");
        }
        String text = request.share() == null ? "" : request.share().trim();
        if (!SHARE.matcher(text).matches()) {
            throw new InvalidPoolException("The share must be a percent with up to two decimals.");
        }
        BigDecimal share = new BigDecimal(text).setScale(2);
        if (share.signum() <= 0 || share.compareTo(MAX) > 0) {
            throw new InvalidPoolException("The share must be more than 0.00 and at most 100.00.");
        }
        LocalDate from = date(request.from(), "from-date");
        LocalDate to = date(request.to(), "to-date");
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidPoolException("The to-date must not be before the from-date.");
        }
        body.set(new ValidPoolMember(request.user().trim(), pool, memberPool.isEmpty() ? request.personId() : null,
                memberPool.isEmpty() ? null : memberPool, share, from, to));
    }

    /** An optional date (yyyy-mm-dd): null when blank, refused when not a date. */
    private static LocalDate date(String text, String what) throws InvalidPoolException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException notADate) {
            throw new InvalidPoolException("The " + what + " must be a date (yyyy-mm-dd).");
        }
    }
}
