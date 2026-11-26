package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The sheet's policy versions: the policy settings (rounding, floor, cap, terms, late-pct, clerk-limit) are versioned
 * together, every change to one of them a new version numbered from 1 in the order made. The version in force on a
 * date is the number of versions whose from-date is on or before it (a version with no from-date counts always).
 */
public final class PolicyVersions {
    public static final Set<String> KEYS = Set.of(ValidateSetting.ROUNDING, ValidateSetting.FLOOR, ValidateSetting.CAP,
            ValidateSetting.TERMS, ValidateSetting.LATE_PCT, ValidateSetting.CLERK_LIMIT);

    /** The from-dates of the versions, in the order made (null: no from-date). */
    private final List<LocalDate> froms = new ArrayList<>();

    /** The setting changed by each version and its value as shown, in the order made. */
    private final List<String> keys = new ArrayList<>();
    private final List<String> values = new ArrayList<>();

    void add(LocalDate from) {
        add(from, null, null);
    }

    void add(LocalDate from, String key, String value) {
        froms.add(from);
        keys.add(key);
        values.add(value);
    }

    /** The versions, oldest first, each with how many of the given claims' policy version it is and the due of those
     *  of them that count, added up. */
    public List<PolicyVersion> list(List<Claim> claims) {
        List<PolicyVersion> out = new ArrayList<>();
        for (int i = 0; i < froms.size(); i++) {
            int version = i + 1;
            List<Claim> mine = claims.stream().filter(c -> c.policy() == version).toList();
            int count = mine.size();
            java.math.BigDecimal dueTotal = java.math.BigDecimal.ZERO.setScale(2);
            for (Claim c : mine) {
                if (c.counting() && c.due() != null && !c.due().isBlank() && !"n/a".equals(c.due())) {
                    dueTotal = dueTotal.add(new java.math.BigDecimal(c.due()));
                }
            }
            LocalDate from = froms.get(i);
            out.add(new PolicyVersion(version, from == null ? "start" : from.toString(), keys.get(i),
                    values.get(i) == null ? "" : values.get(i), count,
                    dueTotal.setScale(2, java.math.RoundingMode.HALF_EVEN).toPlainString()));
        }
        return out;
    }

    /** A setting's stored value as shown: rounding by name, terms whole, others two decimals (blank: none). */
    static String shown(String key, java.math.BigDecimal value) {
        if (ValidateSetting.ROUNDING.equals(key)) {
            return RoundingSetting.text(value);
        }
        if (value == null) {
            return "";
        }
        if (ValidateSetting.TERMS.equals(key)) {
            return String.valueOf(value.intValue());
        }
        return value.setScale(2, java.math.RoundingMode.HALF_EVEN).toPlainString();
    }

    /** The current version number: how many versions have been made (0 with none). */
    public int current() {
        return froms.size();
    }

    /** The version in force on a date. */
    public int on(LocalDate date) {
        int n = 0;
        for (LocalDate from : froms) {
            if (from == null || !from.isAfter(date)) {
                n++;
            }
        }
        return n;
    }
}
