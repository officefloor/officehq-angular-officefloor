package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.sheet.Sheet;

/** The rate form's rules, shared by setting one rate and importing many: checking a rate, setting it
 *  and writing its RATE_SET line. */
public final class RateRules {

    /** The refusal of a grade that is not one of the sheet's grades. */
    public static final String UNKNOWN_GRADE = "The grade must be one of the sheet's grades.";

    /** Refuse {@code grade} when it is not one of the sheet's grades. */
    public static void requireGrade(Sheet sheet, String grade) throws InvalidRateException {
        if (!sheet.hasGrade(grade)) {
            throw new InvalidRateException(UNKNOWN_GRADE);
        }
    }
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern PCT = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");

    private RateRules() {
    }

    /** Check a rate by the rate form's rules: the rate it sets, or why it is refused. */
    public static RateInput check(RateRequest request) throws InvalidRateException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!Sheet.isGradeCode(grade)) {
            throw new InvalidRateException(UNKNOWN_GRADE);
        }
        String pct = request.pct() == null ? "" : request.pct().trim();
        if (!PCT.matcher(pct).matches()) {
            throw new InvalidRateException("The rate must be a percent of 0.00 or more, with up to two decimals.");
        }
        String fromText = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty()) {
            try {
                from = LocalDate.parse(fromText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be a real date (yyyy-mm-dd).");
            }
        }
        String toText = request.to() == null ? "" : request.to().trim();
        LocalDate to = null;
        if (!toText.isEmpty()) {
            try {
                to = LocalDate.parse(toText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The to-date must be a real date (yyyy-mm-dd).");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidRateException("The to-date must not be before the from-date.");
            }
        }
        return new RateInput(grade, new BigDecimal(pct).setScale(2), from, to);
    }

    /** Set the rate as the rate form does: a grade and from-date that already have a rate keep the value
     *  it replaces as an older version, and the new value becomes the rate's newest version. */
    public static void set(RateInput input, Sheet sheet, RateRepository repository, RateVersionRepository versions,
            ClaimRepository claims) {
        java.util.Optional<Rate> existing = repository.findRate(sheet.getId(), input.grade(), input.from());
        Rate rate;
        if (existing.isPresent()) {
            rate = existing.get();
            versions.save(new RateVersion(rate.getId(), rate.getVersion(), rate.getPct(), rate.getTo()));
            rate.setVersion(rate.getVersion() + 1);
        } else {
            rate = new Rate(sheet.getId(), input.grade(), input.from(), input.pct());
        }
        rate.setPct(input.pct());
        rate.setTo(input.to());
        // with a from-date on or after the sheet's today, the rate applies only to claims added from now on
        boolean forward = input.from() != null && sheet.getToday() != null && !input.from().isBefore(sheet.getToday());
        if (!forward) {
            rate.setForwardAfter(null);
        } else if (rate.getForwardAfter() == null || existing.isEmpty()) {
            rate.setForwardAfter(claims.maxKey());
        }
        repository.save(rate);
    }

    /** Write the RATE_SET line for a rate just set. */
    public static void record(RateInput input, Sheet sheet, Audit audit, String user) {
        List<String> fields = new ArrayList<>(List.of("grade=" + input.grade(), "rate=" + input.pct().toPlainString()));
        if (input.from() != null) {
            fields.add("from=" + input.from());
        }
        if (input.to() != null) {
            fields.add("to=" + input.to());
        }
        audit.change("RATE_SET", sheet.getId(), user, fields.toArray(String[]::new));
    }
}
