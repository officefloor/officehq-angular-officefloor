package net.officefloor.hq.app.pool;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads a pool member (a person, or another pool); refuses a missing pool or member, a share that is not more than 0.00 and at most 100.00 with two decimals, a from or to that is not a date (yyyy-mm-dd), or a to before the from. */
public class ValidatePoolMember {
    private static final Pattern SHARE = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");

    public void validate(@RequestBody(required = false) PoolMemberRequest request, Out<ValidPoolMember> body)
            throws InvalidPoolException {
        String pool = request == null || request.pool() == null ? "" : request.pool().trim();
        if (pool.isEmpty()) throw new InvalidPoolException("Choose a pool.");
        String memberPool = request.memberPool() == null ? "" : request.memberPool().trim();
        long personId = 0;
        if (memberPool.isEmpty()) {
            try {
                personId = Long.parseLong(request.personId() == null ? "" : request.personId().trim());
            } catch (NumberFormatException e) {
                throw new InvalidPoolException("Choose a person or a pool.");
            }
        }
        String share = request.share() == null ? "" : request.share().trim();
        if (!SHARE.matcher(share).matches()) {
            throw new InvalidPoolException("A share is a percent with at most two decimals.");
        }
        String[] parts = share.split("\\.");
        String frac = parts.length > 1 ? (parts[1] + "0").substring(0, 2) : "00";
        int cents = Integer.parseInt(parts[0]) * 100 + Integer.parseInt(frac);
        if (cents <= 0 || cents > 10000) {
            throw new InvalidPoolException("A share is more than 0.00 and at most 100.00.");
        }
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidPoolException("A membership's to-date must be on or after its from-date.");
        }
        body.set(new ValidPoolMember(pool, personId, memberPool.isEmpty() ? null : memberPool, cents, from, to));
    }

    /** The date, or null when blank. */
    private static LocalDate date(String text, String which) throws InvalidPoolException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return null;
        try {
            if (!t.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", t, 0);
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidPoolException("A membership's " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
