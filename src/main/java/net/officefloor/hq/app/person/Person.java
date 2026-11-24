package net.officefloor.hq.app.person;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** A person on a sheet: a name and their dated grades (A, B or C), see {@link #gradeOn}. */
@Entity
@Table(name = "person")
@org.hibernate.annotations.SQLRestriction("merged_into is null")
public class Person {

    /** The person this one was merged into, while merged (hidden from every load); null otherwise. */
    @Column(name = "merged_into")
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private Long mergedInto;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(nullable = false)
    private String name;

    /** The name as compared for uniqueness on the sheet: trimmed and lower-cased. */
    @Column(name = "name_key", nullable = false)
    private String nameKey;

    /** The grade last recorded; kept for the column, never read (see {@link #grades}). */
    @Column(nullable = false)
    private String grade;

    /** The person's grades, each in force from its from-date until the next takes over. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "person_grade", joinColumns = @JoinColumn(name = "person_id"))
    private List<PersonGrade> grades = new ArrayList<>();

    /** Raised by one on each save of an edit; an edit loaded at another version is refused. */
    @Version
    @Column(nullable = false)
    private long version;

    /** The date the person is retired from; null while not retired. Set at all, they count as retired. */
    @Column(name = "retired_from")
    private LocalDate retiredFrom;

    /** The person's past retirements, each from its retirement date to the day they were unretired. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "person_past_retirement", joinColumns = @JoinColumn(name = "person_id"))
    private List<PastRetirement> pastRetirements = new ArrayList<>();

    /** The person's snapshots, oldest first: one per SNAPSHOT written for them. Not an edit, so the
     *  version is not raised. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "person_snapshot", joinColumns = @JoinColumn(name = "person_id"))
    @jakarta.persistence.OrderColumn(name = "seq")
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private List<PersonSnapshot> snapshots = new ArrayList<>();

    /** The retired single on-hold flag; kept for the column, never read (see {@link #holds}). */
    @Column(nullable = false)
    private boolean held;

    /** The person's holds over time: their OPEN claims dated within one count in no live total. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "person_hold", joinColumns = @JoinColumn(name = "person_id"))
    private List<PersonHold> holds = new ArrayList<>();

    /** The person's aliases: other names they are found by. Adding one does not raise the version. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "person_alias", joinColumns = @JoinColumn(name = "person_id"))
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private List<PersonAlias> aliases = new ArrayList<>();

    /** The person's own terms in days (null: none); they take over from their grade's and the sheet's. */
    @Column(name = "terms")
    private Integer terms;

    /** The person's dated terms, each in force from its from-date until the next takes over (before the
     *  earliest, {@link #terms} applies); a dated entry with no terms means none (the grade's or sheet's). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "person_terms", joinColumns = @JoinColumn(name = "person_id"))
    private List<PersonTerms> datedTerms = new ArrayList<>();

    /** The person's contact, trimmed and lower-cased; null when none. No two people on a sheet share one. */
    @Column(name = "contact")
    private String contact;

    /** The person's tags, sorted and comma separated (see {@link net.officefloor.hq.app.claim.ClaimTags}); null when none. */
    @Column(name = "tags")
    private String tags;

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    /** The person's place in the sheet's list (lower first); not part of an edit's version. */
    @Column(nullable = false)
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private long position;

    /** The id of the sheet the person was last transferred from; null for a person never transferred. */
    @Column(name = "origin")
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private String origin;

    /** The sheet's today on which the person arrived on this sheet by transfer; null when they did not. */
    @Column(name = "arrived_on")
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private java.time.LocalDate arrivedOn;

    /** The reason the person is flagged; null when never flagged. Not an edit, so the version is not raised. */
    @Column(name = "flag_reason")
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private String flagReason;

    /** The last day (inclusive) the flag is in force; null when never flagged. */
    @Column(name = "flag_until")
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private LocalDate flagUntil;

    /** The user who may approve or reject the person's PENDING claims as a steward may; null when none.
     *  Not an edit, so the version is not raised. */
    @Column(name = "approver")
    @org.hibernate.annotations.OptimisticLock(excluded = true)
    private String approver;

    protected Person() {
    }

    /** Hide the person as merged into {@code intoId}: their aliases are dropped (the caller keeps them)
     *  and their name is freed on the sheet until the merge is undone (see {@link #restoreFromMerge}). */
    public void hideAsMerged(Long intoId) {
        this.mergedInto = intoId;
        this.nameKey = "#merged#" + id;
        this.aliases.clear();
    }

    /** Back from a merge: their name and {@code ownAliases} again, at {@code position} in the list. */
    public void restoreFromMerge(List<String> ownAliases, long position) {
        this.mergedInto = null;
        this.nameKey = nameKey(name);
        this.position = position;
        this.aliases.clear();
        ownAliases.forEach(this::addAlias);
    }

    /** Drop the alias whose key (see {@link #nameKey}) is {@code key}, if any. */
    public void removeAliasKey(String key) {
        aliases.removeIf(a -> a.getAliasKey().equals(key));
    }

    /** The person's approver; null when none. */
    public String getApprover() {
        return approver;
    }

    /** Set the person's approver (null or blank: none). */
    public void setApprover(String approver) {
        this.approver = approver == null || approver.isBlank() ? null : approver;
    }

    /** Flag the person with {@code reason} until {@code until} (inclusive), replacing any flag. */
    public void flag(String reason, LocalDate until) {
        this.flagReason = reason;
        this.flagUntil = until;
    }

    /** Whether the person's flag is in force on {@code today} (on or before its until-date). */
    public boolean flaggedOn(LocalDate today) {
        return flagReason != null && flagUntil != null && today != null && !today.isAfter(flagUntil);
    }

    /** The flag's reason while it is in force on {@code today}, else "". */
    public String flagShownOn(LocalDate today) {
        return flaggedOn(today) ? flagReason : "";
    }

    /** The sheet's today on which the person arrived on this sheet by transfer; null when they did not. */
    public java.time.LocalDate getArrivedOn() {
        return arrivedOn;
    }

    /** The id of the sheet the person was last transferred from; null when never transferred. */
    public String getOrigin() {
        return origin;
    }

    public long getPosition() {
        return position;
    }

    public void setPosition(long position) {
        this.position = position;
    }

    public String getContact() {
        return contact;
    }

    public void setContact(String contact) {
        this.contact = contactKey(contact);
    }

    /** A contact as stored: trimmed and lower-cased; null when blank. */
    public static String contactKey(String contact) {
        if (contact == null || contact.isBlank()) {
            return null;
        }
        return contact.trim().toLowerCase(Locale.ROOT);
    }

    public Integer getTerms() {
        return terms;
    }

    public void setTerms(Integer terms) {
        this.terms = terms;
    }

    /** The person's own terms in force on {@code date} (null: none): those of the dated terms with the
     *  latest from-date on or before it, else the terms from the beginning of time. */
    public Integer ownTermsOn(LocalDate date) {
        PersonTerms best = null;
        for (PersonTerms t : datedTerms) {
            if (!t.getFrom().isAfter(date) && (best == null || t.getFrom().isAfter(best.getFrom()))) {
                best = t;
            }
        }
        return best != null ? best.getTerms() : terms;
    }

    /** Record {@code terms} (null: none) from {@code from}, replacing those recorded for that same from-date. */
    public void recordTerms(Integer terms, LocalDate from) {
        datedTerms.removeIf(t -> t.getFrom().equals(from));
        datedTerms.add(new PersonTerms(from, terms));
    }

    /** The terms in days in force for this person on {@code date} (a claim takes them on the day it is created): their own terms in force on that
     *  date, else those of the grade in force on that date, else the sheet's, each as in force on {@code date}. */
    public int termsOn(net.officefloor.hq.app.sheet.Sheet sheet, LocalDate date) {
        Integer own = ownTermsOn(date);
        return own != null ? own : sheet.termsFor(gradeOn(date), date);
    }

    public Person(String sheetId, String name, String grade) {
        this.sheetId = sheetId;
        setName(name);
        this.grade = grade;
        this.grades.add(new PersonGrade(null, grade)); // the first grade applies from the beginning of time
    }

    public Long getId() {
        return id;
    }

    public String getSheetId() {
        return sheetId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name.trim();
        this.nameKey = nameKey(name);
    }

    /** The key two names are compared by: trimmed and lower-cased. */
    public static String nameKey(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public long getVersion() {
        return version;
    }

    /** The grade in force on {@code date}: the one whose from-date is the latest on or before it (no
     *  from-date counts as the earliest); the earliest one when none has started by then. */
    public String gradeOn(LocalDate date) {
        PersonGrade best = null;
        PersonGrade earliest = null;
        for (PersonGrade g : grades) {
            if (earliest == null || (g.getFrom() == null)
                    || (earliest.getFrom() != null && g.getFrom().isBefore(earliest.getFrom()))) {
                earliest = g;
            }
            if (g.getFrom() != null && g.getFrom().isAfter(date)) {
                continue;
            }
            if (best == null || (best.getFrom() == null && g.getFrom() != null)
                    || (best.getFrom() != null && g.getFrom() != null && g.getFrom().isAfter(best.getFrom()))) {
                best = g;
            }
        }
        return best != null ? best.getGrade() : earliest != null ? earliest.getGrade() : grade;
    }

    /** The person's grade records, as kept. */
    public List<PersonGrade> getGrades() {
        return List.copyOf(grades);
    }

    /** Record {@code grade} from {@code from}, replacing the grade recorded for that same from-date. */
    public void recordGrade(String grade, LocalDate from) {
        this.grade = grade;
        grades.removeIf(g -> Objects.equals(g.getFrom(), from));
        grades.add(new PersonGrade(from, grade));
    }

    /** Re-grade every grade record of {@code from} as {@code into}, whatever its from-date (a retroactive
     *  grade merge): the claims of any date then use {@code into}'s rates, terms and thresholds. */
    public void regradeAll(String from, String into) {
        for (int i = 0; i < grades.size(); i++) {
            PersonGrade g = grades.get(i);
            if (from.equals(g.getGrade())) {
                grades.set(i, new PersonGrade(g.getFrom(), into));
            }
        }
        if (from.equals(this.grade)) {
            this.grade = into;
        }
    }

    public LocalDate getRetiredFrom() {
        return retiredFrom;
    }

    public void setRetiredFrom(LocalDate retiredFrom) {
        this.retiredFrom = retiredFrom;
    }

    /** A person with a retirement date counts as retired, whatever the date. */
    public boolean isRetired() {
        return retiredFrom != null;
    }

    /** Whether a claim on {@code date} is after the person's retirement date, or after the from and
     *  before the to of one of their past retirements (and so refused). */
    public boolean retiredBefore(LocalDate date) {
        return (retiredFrom != null && date.isAfter(retiredFrom))
                || pastRetirements.stream().anyMatch(r -> r.excludes(date));
    }

    /** The retirement in force on {@code date} as a claim would be refused by it (see {@link #retiredBefore}):
     *  "from &lt;from&gt;" for the current one, "from &lt;from&gt; to &lt;to&gt;" for a past one. */
    public String retirementCovering(LocalDate date) {
        if (retiredFrom != null && date.isAfter(retiredFrom)) {
            return "from " + retiredFrom;
        }
        return pastRetirements.stream().filter(r -> r.excludes(date)).findFirst()
                .map(r -> "from " + r.getFrom() + " to " + r.getTo()).orElse("");
    }

    /** Unretire the person on {@code on}: the retirement is kept as a past one, from its date to {@code on}. */
    public void unretire(LocalDate on) {
        pastRetirements.add(new PastRetirement(retiredFrom, on));
        retiredFrom = null;
    }

    /** Keep a snapshot of the person's {@code dueTotal} on {@code dayLeft}, the day the sheet's today leaves. */
    public void snapshot(LocalDate dayLeft, String dueTotal) {
        snapshots.add(new PersonSnapshot(dayLeft, dueTotal));
    }

    /** The person's snapshot lines, oldest first. */
    public List<String> snapshotLines() {
        return snapshots.stream().map(PersonSnapshot::line).toList();
    }

    /** The person's past retirements, in the order they ended. */
    public List<PastRetirement> getPastRetirements() {
        return List.copyOf(pastRetirements);
    }

    /** Whether the person's retirement date is reached on {@code today} (today on or after it): their
     *  OPEN and PENDING claims, unless a statement binds them, then count in no live total. */
    public boolean retiredOn(LocalDate today) {
        return retiredFrom != null && today != null && !today.isBefore(retiredFrom);
    }

    /** Whether the person has any hold. */
    public boolean isHeld() {
        return !holds.isEmpty();
    }

    /** Whether a hold of the person covers {@code date}. */
    public boolean heldOn(LocalDate date) {
        return holds.stream().anyMatch(h -> h.covers(date));
    }

    /** The person's holds, by from-date (then to-date, open-ended last). */
    public List<PersonHold> getHolds() {
        return holds.stream()
                .sorted(java.util.Comparator.comparing(PersonHold::getFrom, java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder()))
                        .thenComparing(PersonHold::getTo, java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .toList();
    }

    public void addHold(PersonHold hold) {
        holds.add(hold);
    }

    /** The person's aliases, in the order they were added. */
    public List<PersonAlias> getAliases() {
        return aliases;
    }

    /** Move the person to another sheet: their aliases go with them, their holds are dropped. */
    public void transferTo(String toSheetId, java.time.LocalDate arrivedOn) {
        this.origin = this.sheetId;
        this.arrivedOn = arrivedOn;
        this.sheetId = toSheetId;
        List<String> names = aliases.stream().map(PersonAlias::getAlias).toList();
        aliases.clear();
        names.forEach(this::addAlias);
        holds.clear();
    }

    public void addAlias(String alias) {
        aliases.add(new PersonAlias(sheetId, alias));
    }

    /** Whether {@code key} (see {@link #nameKey}) is one of the person's aliases. */
    public boolean hasAliasKey(String key) {
        return aliases.stream().anyMatch(a -> a.getAliasKey().equals(key));
    }

    /** The person's aliases sorted as names are compared, comma and space separated ("" when none). */
    public String aliasesShown() {
        return aliases.stream()
                .sorted(java.util.Comparator.comparing(PersonAlias::getAliasKey).thenComparing(PersonAlias::getAlias))
                .map(PersonAlias::getAlias)
                .collect(java.util.stream.Collectors.joining(", "));
    }

    /** A copy of this person on the sheet {@code sheetId}, for a clone: their name, grades, terms,
     *  contact, tags, aliases, holds, retirements, place in the list and origin. */
    public Person cloneTo(String sheetId) {
        Person copy = new Person();
        copy.sheetId = sheetId;
        copy.name = name;
        copy.nameKey = nameKey;
        copy.grade = grade;
        grades.forEach(g -> copy.grades.add(new PersonGrade(g.getFrom(), g.getGrade())));
        copy.retiredFrom = retiredFrom;
        pastRetirements.forEach(r -> copy.pastRetirements.add(new PastRetirement(r.getFrom(), r.getTo())));
        copy.held = held;
        holds.forEach(h -> copy.holds.add(new PersonHold(h.getFrom(), h.getTo())));
        aliases.forEach(a -> copy.aliases.add(new PersonAlias(sheetId, a.getAlias())));
        copy.terms = terms;
        datedTerms.forEach(t -> copy.datedTerms.add(new PersonTerms(t.getFrom(), t.getTerms())));
        copy.contact = contact;
        copy.tags = tags;
        copy.position = position;
        copy.origin = origin;
        return copy;
    }
}
