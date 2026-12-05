package net.officefloor.hq.app.history;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.setting.SettingsRepository;

/**
 * A sheet as it stood after a change: its people, claims, rates, dated settings (by key, oldest from-date first)
 * and policy date as set (null: blank), with the sheet's today when the change was made.
 */
public record SheetSnapshot(LocalDate today, List<Person> people, List<Claim> claims, List<Rate> rates,
        Map<String, List<SettingsRepository.Dated>> settings, LocalDate policyDateSet) implements Serializable {

    /** The person with this id then, or null when not on the sheet then. */
    public Person person(long id) {
        for (Person p : people) {
            if (p.id() == id) return p;
        }
        return null;
    }

    /** The person's claims then, in the sheet's order. */
    public List<Claim> claimsOf(long personId) {
        return claims.stream().filter(c -> c.personId() == personId).toList();
    }

    /** A dated setting's value in force on a date then: the latest from-date on or before it; null when none or none set. */
    public Long valueOn(String key, LocalDate date) {
        Long found = null;
        for (SettingsRepository.Dated d : settings.getOrDefault(key, List.of())) {
            if (!LocalDate.parse(d.from()).isAfter(date)) found = d.value();
        }
        return found;
    }

    /** The floor in cents in force on a date then (1.00 before any). */
    public long floor(LocalDate date) {
        Long v = valueOn("floor", date);
        return v == null ? SettingsRepository.DEFAULT_FLOOR : v;
    }

    /** The late percent in hundredths of a percent in force on a date then (0.00 before any). */
    public long latePct(LocalDate date) {
        Long v = valueOn("late-pct", date);
        return v == null ? SettingsRepository.DEFAULT_LATE_PCT : v;
    }

    /** The cap in cents in force on a date then; null when none. */
    public Long cap(LocalDate date) {
        return valueOn("cap", date);
    }

    /** The policy date in force then, with {@code today} standing in for the sheet's today. */
    public LocalDate policyDate(LocalDate today) {
        return policyDateSet == null ? today : policyDateSet;
    }
}
