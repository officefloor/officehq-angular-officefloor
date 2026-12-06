package net.officefloor.hq.app.history;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.setting.DelegationResponse;
import net.officefloor.hq.app.setting.RoleResponse;
import net.officefloor.hq.app.setting.SettingsRepository;

/**
 * A sheet as it stood after a change: its people, claims, rates, dated settings (by key, oldest from-date first)
 * and policy date as set (null: blank), with the sheet's today when the change was made; and its periods, each
 * claim's status log lines (by claim id), the roles, the permission matrix as set, the period numbering date
 * (null: off), the grace days (null: off), the delegations, every watch (by user, the people's ids) and whether
 * it was archived, the entry date (null: off), the reason each voided claim was voided with (by claim id), the pot
 * in cents (null: none) and the pools with their members (null for a snapshot taken before they were kept), and
 * the from-date of each policy version, version 1 first (null for a snapshot taken before they were kept).
 */
public record SheetSnapshot(LocalDate today, List<Person> people, List<Claim> claims, List<Rate> rates,
        Map<String, List<SettingsRepository.Dated>> settings, LocalDate policyDateSet, List<Period> periods,
        Map<Long, List<String>> claimLog, List<RoleResponse> roles, Map<String, String> permissions,
        LocalDate periodNumberingFrom, Integer graceDays, List<DelegationResponse> delegations,
        Map<String, Set<Long>> watches, boolean archived, LocalDate entryDate,
        Map<Long, String> voidReasons, Long pot, List<net.officefloor.hq.app.pool.PoolResponse> pools,
        List<String> policyVersions)
        implements Serializable {

    /** A sheet before any change was made to it: nothing on it, nothing set. */
    public static SheetSnapshot empty(LocalDate today) {
        return new SheetSnapshot(today, List.of(), List.of(), List.of(), Map.of(), null, List.of(), Map.of(),
                List.of(), Map.of(), null, null, List.of(), Map.of(), false, null, Map.of(), null, List.of(), List.of());
    }

    /** The reason the claim was voided with then, or null when none (also for a snapshot taken before they were kept). */
    public String voidReason(long claimId) {
        return voidReasons == null ? null : voidReasons.get(claimId);
    }

    /** The ids of the people the user watched then. */
    public Set<Long> watchedBy(String user) {
        return watches.getOrDefault(user, Set.of());
    }

    /** The value of a dated key in force on a date then, or {@code start} when none is recorded by then. */
    public long valueOrStart(String key, LocalDate date, long start) {
        Long v = valueOn(key, date);
        return v == null ? start : v;
    }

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

    /** The grace days then for a claim of {@code person}'s dated {@code date}: those of their grade in force on it (0 for none). */
    public int graceOn(Person person, LocalDate date) {
        Long v = valueOn("grace-" + person.gradeOn(date), date);
        return v == null ? 0 : v.intValue();
    }

    /** The cap in cents in force on a date then; null when none. */
    public Long cap(LocalDate date) {
        return valueOn("cap", date);
    }

    /** The rounding mode in force on a date then (SettingsRepository.ROUNDING_*); null when none. */
    public Long rounding(LocalDate date) {
        return valueOn("rounding", date);
    }

    /** The policy date in force then, with {@code today} standing in for the sheet's today. */
    public LocalDate policyDate(LocalDate today) {
        return policyDateSet == null ? today : policyDateSet;
    }
}
