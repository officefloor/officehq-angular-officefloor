package net.officefloor.hq.app.sheet;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;

/** A sheet, chosen by its id. Everything else in the app is kept per sheet. */
@Entity
@Table(name = "sheet")
public class Sheet {

    @Id
    private String id;

    /** The sheet's "today": the only date the app's date-dependent rules and defaults may use. */
    @Column(nullable = false)
    private LocalDate today;

    /** The settings that carry a figure, each value recorded from its from-date (see
     *  {@link SheetSetting}). The sheet's old columns for them are no longer read. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_setting", joinColumns = @JoinColumn(name = "sheet_id"))
    private List<SheetSetting> settings = new ArrayList<>();

    /** The sheet's policy versions, in the order made: each change to a policy setting (see
     *  {@link #POLICY_KEYS}) is one, numbered from 1 by its place here. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_policy_version", joinColumns = @JoinColumn(name = "sheet_id"))
    @jakarta.persistence.OrderColumn(name = "seq")
    private List<PolicyVersion> policyVersions = new ArrayList<>();

    /** The sheet's holidays: a claim's due-by, fixed when it is created, counts business days, skipping them. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_holiday", joinColumns = @JoinColumn(name = "sheet_id"))
    @Column(name = "holiday", nullable = false)
    private java.util.Set<LocalDate> holidays = new java.util.HashSet<>();

    /** Every tag ever used on the sheet's claims and people. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_tag", joinColumns = @JoinColumn(name = "sheet_id"))
    @Column(name = "tag", nullable = false)
    private java.util.Set<String> tags = new java.util.HashSet<>();

    /** The sheet's list of void reasons: while it is not empty, voiding a claim needs one of them. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_void_reason", joinColumns = @JoinColumn(name = "sheet_id"))
    @Column(name = "reason", nullable = false)
    private java.util.Set<String> voidReasons = new java.util.HashSet<>();

    /** The grades added to the sheet beyond A, B and C, in the order they were added. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_grade", joinColumns = @JoinColumn(name = "sheet_id"))
    @jakarta.persistence.OrderColumn(name = "seq")
    @Column(name = "grade", nullable = false)
    private List<String> addedGrades = new ArrayList<>();

    /** The sheet's retired grades: none of them can be chosen for a person. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_retired_grade", joinColumns = @JoinColumn(name = "sheet_id"))
    @Column(name = "grade", nullable = false)
    private java.util.Set<String> retiredGrades = new java.util.HashSet<>();

    /** The sheet's notes, in the order they were added. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_note", joinColumns = @JoinColumn(name = "sheet_id"))
    @jakarta.persistence.OrderColumn(name = "seq")
    private List<SheetNote> notes = new ArrayList<>();

    /** The sheet's claim templates, one per name. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_claim_template", joinColumns = @JoinColumn(name = "sheet_id"))
    private List<ClaimTemplate> templates = new ArrayList<>();

    /** The sheet's pools. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_pool", joinColumns = @JoinColumn(name = "sheet_id"))
    private List<Pool> pools = new ArrayList<>();

    /** The members of the sheet's pools. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_pool_member", joinColumns = @JoinColumn(name = "sheet_id"))
    private List<PoolMember> poolMembers = new ArrayList<>();

    /** The sheet's crews. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_crew", joinColumns = @JoinColumn(name = "sheet_id"))
    private List<Crew> crews = new ArrayList<>();

    /** The members of the sheet's crews. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_crew_member", joinColumns = @JoinColumn(name = "sheet_id"))
    private List<CrewMember> crewMembers = new ArrayList<>();

    /** The sheet's plans (see {@link Plan}). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sheet_plan", joinColumns = @JoinColumn(name = "sheet_id"))
    private List<Plan> plans = new ArrayList<>();

    /** The sheet's plans, in the order they were added. */
    public List<Plan> getPlans() {
        return plans == null ? List.of()
                : plans.stream().sorted(java.util.Comparator.comparingInt(Plan::getSeq)).toList();
    }

    /** Add a plan for the person of {@code personId} (its claims made on the sheet {@code target}, null: this one); the plan added. */
    public Plan addPlan(Long personId, BigDecimal amount, LocalDate start, int every, Integer day, LocalDate end,
            String target) {
        if (plans == null) {
            plans = new ArrayList<>();
        }
        Plan plan = new Plan(plans.stream().mapToInt(Plan::getSeq).max().orElse(0) + 1, personId, amount, start,
                every, day, end, target);
        plans.add(plan);
        return plan;
    }

    /** Move the plans of the person of {@code fromId} to the person of {@code intoId}. */
    public void mergePlans(Long fromId, Long intoId) {
        if (plans != null) {
            plans.stream().filter(p -> java.util.Objects.equals(p.getPersonId(), fromId))
                    .forEach(p -> p.setPersonId(intoId));
        }
    }

    /** The sheet's pools, in the order they were added. */
    public List<Pool> getPools() {
        return pools == null ? List.of()
                : pools.stream().sorted(java.util.Comparator.comparingInt(Pool::getSeq)).toList();
    }

    /** Add a pool named {@code name}; false when the sheet already has one of that name. */
    public boolean addPool(String name) {
        if (pools == null) {
            pools = new ArrayList<>();
        }
        if (pools.stream().anyMatch(p -> p.getName().equals(name))) {
            return false;
        }
        pools.add(new Pool(name, pools.stream().mapToInt(Pool::getSeq).max().orElse(0) + 1));
        return true;
    }

    /** Whether the sheet has a pool named {@code name}. */
    public boolean hasPool(String name) {
        return pools != null && pools.stream().anyMatch(p -> p.getName().equals(name));
    }

    /** The members of the pool named {@code pool}, in the order they were added. */
    public List<PoolMember> poolMembers(String pool) {
        return poolMembers == null ? List.of()
                : poolMembers.stream().filter(m -> m.getPool().equals(pool))
                        .sorted(java.util.Comparator.comparingInt(PoolMember::getSeq)).toList();
    }

    /** Move the pool memberships of the person of {@code fromId} to the person of {@code intoId}: where
     *  the latter is already a member, the shares are added (keeping their place); otherwise they take
     *  the former's place. */
    public void mergePoolMembers(Long fromId, Long intoId) {
        if (poolMembers == null) {
            return;
        }
        List<PoolMember> moving = poolMembers.stream().filter(m -> java.util.Objects.equals(m.getPersonId(), fromId)).toList();
        for (PoolMember from : moving) {
            poolMembers.remove(from);
            PoolMember existing = poolMembers.stream()
                    .filter(m -> m.getPool().equals(from.getPool()) && java.util.Objects.equals(m.getPersonId(), intoId))
                    .findFirst().orElse(null);
            if (existing != null) {
                poolMembers.remove(existing);
                poolMembers.add(new PoolMember(existing.getPool(), intoId, existing.getShare().add(from.getShare()),
                        existing.getSeq()).dated(existing.getFrom(), existing.getTo()));
            } else {
                poolMembers.add(new PoolMember(from.getPool(), intoId, from.getShare(), from.getSeq())
                        .dated(from.getFrom(), from.getTo()));
            }
        }
    }

    /** Drop every pool membership of the person. */
    public void removePoolMembers(Long personId) {
        if (poolMembers != null) {
            poolMembers.removeIf(m -> java.util.Objects.equals(m.getPersonId(), personId));
        }
    }

    /** The name of the pool the pool named {@code pool} is a member of, or null when none. */
    public String parentPool(String pool) {
        return poolMembers == null ? null
                : poolMembers.stream().filter(m -> pool.equals(m.getMemberPool())).map(PoolMember::getPool)
                        .findFirst().orElse(null);
    }

    /** How many pools deep the chain below the pool named {@code pool} goes, counting itself (1: no pool
     *  members). */
    public int poolHeight(String pool) {
        return poolHeight(pool, new java.util.HashSet<>());
    }

    private int poolHeight(String pool, java.util.Set<String> seen) {
        if (!seen.add(pool)) {
            return 0;
        }
        int below = 0;
        for (PoolMember m : poolMembers(pool)) {
            if (m.getMemberPool() != null) {
                below = Math.max(below, poolHeight(m.getMemberPool(), seen));
            }
        }
        seen.remove(pool);
        return below + 1;
    }

    /** How many pools deep the pool named {@code pool} sits, counting itself (1: a member of none). */
    public int poolDepth(String pool) {
        int depth = 1;
        java.util.Set<String> seen = new java.util.HashSet<>(List.of(pool));
        for (String up = parentPool(pool); up != null && seen.add(up); up = parentPool(up)) {
            depth++;
        }
        return depth;
    }

    /** Whether the pool named {@code pool} is, or contains through any chain, the pool named {@code other}. */
    public boolean poolContains(String pool, String other) {
        java.util.Deque<String> todo = new java.util.ArrayDeque<>(List.of(pool));
        java.util.Set<String> seen = new java.util.HashSet<>();
        while (!todo.isEmpty()) {
            String next = todo.pop();
            if (next.equals(other)) {
                return true;
            }
            if (seen.add(next)) {
                poolMembers(next).stream().map(PoolMember::getMemberPool).filter(java.util.Objects::nonNull)
                        .forEach(todo::push);
            }
        }
        return false;
    }

    /** Add the pool named {@code member} to the pool named {@code pool} with {@code share}. The caller
     *  checks it is not already a member of a pool, does not make a cycle and keeps chains three deep. */
    public void addPoolPoolMember(String pool, String member, BigDecimal share, LocalDate from, LocalDate to) {
        if (poolMembers == null) {
            poolMembers = new ArrayList<>();
        }
        poolMembers.add(PoolMember.ofPool(pool, member, share,
                poolMembers.stream().mapToInt(PoolMember::getSeq).max().orElse(0) + 1).dated(from, to));
    }

    /** Add the person of {@code personId} to the pool named {@code pool} with {@code share}; false when
     *  they are already in it. The membership runs from {@code from} to {@code to} (either null: open). */
    public boolean addPoolMember(String pool, Long personId, BigDecimal share, LocalDate from, LocalDate to) {
        if (poolMembers == null) {
            poolMembers = new ArrayList<>();
        }
        if (poolMembers.stream().anyMatch(m -> m.getPool().equals(pool) && personId.equals(m.getPersonId()))) {
            return false;
        }
        poolMembers.add(new PoolMember(pool, personId, share,
                poolMembers.stream().mapToInt(PoolMember::getSeq).max().orElse(0) + 1).dated(from, to));
        return true;
    }

    /** The members of the crew named {@code crew} as a pool: its lead then its members in the order added,
     *  at equal shares of 100.00 (split as patrons' shares are, the remainder on the first). Only those still
     *  on the sheet ({@code present}) take a share. Not stored. */
    public List<PoolMember> crewPoolMembers(String crew, java.util.Set<Long> present) {
        Crew c = crew(crew);
        if (c == null) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        if (c.getLeadId() != null && present.contains(c.getLeadId())) {
            ids.add(c.getLeadId());
        }
        crewMembers(crew).stream().map(CrewMember::getPersonId).filter(present::contains).forEach(ids::add);
        if (ids.isEmpty()) {
            return List.of();
        }
        List<BigDecimal> shares = net.officefloor.hq.app.person.PersonResponse.shares(ids.size());
        List<PoolMember> out = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            out.add(new PoolMember(crew, ids.get(i), shares.get(i), i + 1));
        }
        return out;
    }

    /** The sheet's crews, in the order they were added. */
    public List<Crew> getCrews() {
        return crews == null ? List.of()
                : crews.stream().sorted(java.util.Comparator.comparingInt(Crew::getSeq)).toList();
    }

    /** The crew named {@code name}, or null when the sheet has none. */
    public Crew crew(String name) {
        return crews == null ? null : crews.stream().filter(c -> c.getName().equals(name)).findFirst().orElse(null);
    }

    /** Add a crew named {@code name} led by the person of {@code leadId}; false when the sheet already has
     *  one of that name. */
    public boolean addCrew(String name, Long leadId) {
        if (crews == null) {
            crews = new ArrayList<>();
        }
        if (crew(name) != null) {
            return false;
        }
        crews.add(new Crew(name, leadId, crews.stream().mapToInt(Crew::getSeq).max().orElse(0) + 1));
        return true;
    }

    /** The members of the crew named {@code crew}, in the order they were added. */
    public List<CrewMember> crewMembers(String crew) {
        return crewMembers == null ? List.of()
                : crewMembers.stream().filter(m -> m.getCrew().equals(crew))
                        .sorted(java.util.Comparator.comparingInt(CrewMember::getSeq)).toList();
    }

    /** Add the person of {@code personId} to the crew named {@code crew}; the caller checks the crew
     *  exists, and the person is neither its lead nor already in it. */
    public void addCrewMember(String crew, Long personId) {
        if (crewMembers == null) {
            crewMembers = new ArrayList<>();
        }
        crewMembers.add(new CrewMember(crew, personId,
                crewMembers.stream().mapToInt(CrewMember::getSeq).max().orElse(0) + 1));
    }

    /** Move the crews of the person of {@code fromId} to the person of {@code intoId}: a crew they lead is
     *  led by the other; a membership moves unless the other leads that crew or is already in it. */
    public void mergeCrews(Long fromId, Long intoId) {
        if (crews != null) {
            crews.stream().filter(c -> java.util.Objects.equals(c.getLeadId(), fromId))
                    .forEach(c -> c.setLeadId(intoId));
        }
        if (crewMembers == null) {
            return;
        }
        List<CrewMember> moving = crewMembers.stream()
                .filter(m -> java.util.Objects.equals(m.getPersonId(), fromId)).toList();
        crewMembers.removeAll(moving);
        for (CrewMember m : moving) {
            Crew c = crew(m.getCrew());
            boolean taken = (c != null && java.util.Objects.equals(c.getLeadId(), intoId))
                    || crewMembers.stream().anyMatch(o -> o.getCrew().equals(m.getCrew())
                            && java.util.Objects.equals(o.getPersonId(), intoId));
            if (!taken) {
                crewMembers.add(new CrewMember(m.getCrew(), intoId, m.getSeq()));
            }
        }
        // a crew the other led and the merged person was a member of: the other stays its lead only
        crewMembers.removeIf(m -> {
            Crew c = crew(m.getCrew());
            return c != null && java.util.Objects.equals(c.getLeadId(), m.getPersonId());
        });
    }

    /** Drop every crew membership of the person. */
    public void removeCrewMembers(Long personId) {
        if (crewMembers != null) {
            crewMembers.removeIf(m -> java.util.Objects.equals(m.getPersonId(), personId));
        }
    }

    /** The sheet's claim templates, sorted by name. */
    public List<ClaimTemplate> getTemplates() {
        return templates == null ? List.of()
                : templates.stream().sorted(java.util.Comparator.comparing(ClaimTemplate::getName)).toList();
    }

    /** The template named {@code name}, if any. */
    public java.util.Optional<ClaimTemplate> template(String name) {
        return templates == null ? java.util.Optional.empty()
                : templates.stream().filter(t -> t.getName().equals(name)).findFirst();
    }

    /** Save {@code template}, replacing the one of the same name. */
    public void saveTemplate(ClaimTemplate template) {
        if (templates == null) {
            templates = new ArrayList<>();
        }
        templates.removeIf(t -> t.getName().equals(template.getName()));
        templates.add(template);
    }

    /** The sheet's notes, in the order they were added. */
    public List<SheetNote> getNotes() {
        return notes == null ? List.of() : List.copyOf(notes);
    }

    /** Add {@code note} as the sheet's newest note. */
    public void addNote(SheetNote note) {
        if (notes == null) {
            notes = new ArrayList<>();
        }
        notes.add(note);
    }

    /** The sheet's void reasons, sorted. */
    public List<String> getVoidReasons() {
        return voidReasons == null ? List.of() : voidReasons.stream().sorted().toList();
    }

    /** The built-in grades every sheet has. */
    public static final List<String> BASE_GRADES = List.of("A", "B", "C");

    /** A grade code a sheet may add: one to three capital letters. */
    public static boolean isGradeCode(String grade) {
        return grade != null && grade.matches("[A-Z]{1,3}");
    }

    /** The sheet's grades: A, B and C, then those added, in the order they were added. */
    public List<String> getGrades() {
        List<String> all = new ArrayList<>(BASE_GRADES);
        if (addedGrades != null) {
            all.addAll(addedGrades);
        }
        return all;
    }

    /** Whether {@code grade} is one of the sheet's grades. */
    public boolean hasGrade(String grade) {
        return grade != null && getGrades().contains(grade);
    }

    /** Add {@code grade} to the sheet's grades; false when it already is one. */
    public boolean addGrade(String grade) {
        if (hasGrade(grade)) {
            return false;
        }
        if (addedGrades == null) {
            addedGrades = new ArrayList<>();
        }
        return addedGrades.add(grade);
    }

    /** The sheet's retired grades, sorted. */
    public List<String> getRetiredGrades() {
        return retiredGrades == null ? List.of() : retiredGrades.stream().sorted().toList();
    }

    /** Whether {@code grade} is retired on the sheet. */
    public boolean isGradeRetired(String grade) {
        return retiredGrades != null && retiredGrades.contains(grade);
    }

    /** Retire {@code grade}; false when it already is. */
    public boolean retireGrade(String grade) {
        if (retiredGrades == null) {
            retiredGrades = new java.util.HashSet<>();
        }
        return retiredGrades.add(grade);
    }

    /** Put {@code reason} on the list of void reasons; false when it is already there. */
    public boolean addVoidReason(String reason) {
        if (voidReasons == null) {
            voidReasons = new java.util.HashSet<>();
        }
        return voidReasons.add(reason);
    }

    /** Every tag ever used on the sheet's claims and people, sorted. */
    public List<String> getTags() {
        return tags == null ? List.of() : tags.stream().sorted().toList();
    }

    /** Record {@code claimTags} (as held on a claim; null: none) as used on the sheet. */
    public void useTags(String claimTags) {
        if (tags == null) {
            tags = new java.util.HashSet<>();
        }
        tags.addAll(net.officefloor.hq.app.claim.ClaimTags.list(claimTags));
    }

    /** The sheet's holidays, earliest first. */
    public List<LocalDate> getHolidays() {
        return holidays.stream().sorted().toList();
    }

    /** Whether {@code date} is on the sheet's list of holidays. */
    public boolean isHoliday(LocalDate date) {
        return holidays.contains(date);
    }

    /** Put {@code date} on the list of holidays; false when it is already there. */
    public boolean addHoliday(LocalDate date) {
        return holidays.add(date);
    }

    /** Whether {@code date} is a business day on the sheet: not a Saturday, Sunday or holiday. */
    public boolean isBusinessDay(LocalDate date) {
        java.time.DayOfWeek dow = date.getDayOfWeek();
        return dow != java.time.DayOfWeek.SATURDAY && dow != java.time.DayOfWeek.SUNDAY && !holidays.contains(date);
    }

    /** The {@code days}-th business day after {@code date}, counting forward from the day after it and
     *  skipping every Saturday, Sunday and holiday on the sheet ({@code date} itself when 0). */
    public LocalDate businessDaysAfter(LocalDate date, int days) {
        LocalDate d = date;
        int left = days;
        while (left > 0) {
            d = d.plusDays(1);
            if (isBusinessDay(d)) {
                left--;
            }
        }
        return d;
    }

    public static final String CLERK_LIMIT = "clerk-limit";
    public static final String FLOOR = "floor";
    public static final String TERMS = "terms";
    public static final String LATE_PCT = "late-pct";
    public static final String CAP = "cap";
    public static final String PROOF_THRESHOLD = "proof-threshold";
    public static final String NOTE_THRESHOLD = "note-threshold";
    public static final String REVIEW_THRESHOLD = "review-threshold";
    public static final String ROUNDING = "rounding";
    public static final String HALF_UP = "half-up";
    public static final String HALF_EVEN = "half-even";

    /** The policy settings, versioned together: the rounding mode, floor, cap, terms, late percent and
     *  clerk limit (the sheet's own, not a grade's). */
    public static final java.util.Set<String> POLICY_KEYS = java.util.Set.of(ROUNDING, FLOOR, CAP, TERMS, LATE_PCT,
            CLERK_LIMIT);

    /** The number of the current policy version: how many have been made (0: none). */
    public int getPolicyVersion() {
        return policyVersions == null ? 0 : policyVersions.size();
    }

    /** The policy version in force on {@code date}: how many versions have a from-date on or before it
     *  (a version with no from-date counts always). */
    public int policyVersionOn(LocalDate date) {
        if (policyVersions == null) {
            return 0;
        }
        return (int) policyVersions.stream()
                .filter(v -> v.getFrom() == null || (date != null && !v.getFrom().isAfter(date))).count();
    }

    /** The sheet's policy versions, oldest first (version n at index n - 1). */
    public List<PolicyVersion> getPolicyVersions() {
        return policyVersions == null ? List.of() : java.util.Collections.unmodifiableList(policyVersions);
    }

    /** Record a new policy version, in force from {@code from} (null: always), made by setting
     *  {@code key} to {@code value} (null: cleared). */
    public void addPolicyVersion(LocalDate from, String key, String value) {
        if (policyVersions == null) {
            policyVersions = new ArrayList<>();
        }
        policyVersions.add(new PolicyVersion(from, key, value));
    }

    /** The actions the permission matrix covers, in the order they are saved and shown. */
    public static final List<String> PERM_ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");

    /** The key of {@code action}'s permitted roles (not dated: recorded from the beginning of time). */
    public static String permKey(String action) {
        return "perm-" + action;
    }

    /** The roles {@code action} is by when its entry is blank: reassign and reopen by stewards, the
     *  rest (changing the sheet's today too: anyone but a viewer) by clerks and stewards. */
    public static List<String> defaultRoles(String action) {
        return switch (action) {
            case "reassign", "reopen" -> List.of("steward");
            default -> List.of("clerk", "steward");
        };
    }

    /** The permission matrix entry for {@code action}: its roles as saved, comma separated ("" when
     *  blank: the standing rule). */
    public String getPermission(String action) {
        String v = valueOn(permKey(action), today);
        return v == null ? "" : v;
    }

    /** The roles that may take {@code action} now: its entry, or the standing rule when blank. */
    public List<String> permittedRoles(String action) {
        String v = getPermission(action).trim();
        if (v.isEmpty()) {
            return defaultRoles(action);
        }
        return java.util.Arrays.stream(v.split(",")).map(String::trim).filter(r -> !r.isEmpty()).toList();
    }

    /** Whether {@code role} may take {@code action}. */
    public boolean allows(String action, String role) {
        if (net.officefloor.hq.app.setting.SheetRole.VIEWER.equals(role)) {
            return false; // a viewer changes nothing
        }
        if (net.officefloor.hq.app.setting.SheetRole.RESTRICTED.equals(role)) {
            role = net.officefloor.hq.app.setting.SheetRole.CLERK; // a restricted user acts as a clerk
        }
        return permittedRoles(action).contains(role);
    }

    /** Record {@code action}'s permitted roles (text; "" blank: the standing rule), undated. */
    public void setPermission(String action, String roles) {
        settings.removeIf(v -> v.getKey().equals(permKey(action)));
        settings.add(new SheetSetting(permKey(action), null, roles == null || roles.isEmpty() ? null : roles));
    }

    /** The key of {@code grade}'s own terms. */
    public static String gradeTermsKey(String grade) {
        return "terms-" + grade;
    }

    /** The key of {@code grade}'s grace days. */
    public static String gradeGraceKey(String grade) {
        return "grace-" + grade;
    }

    /** {@code grade}'s grace days in force on {@code date} (null: none). */
    public Integer graceFor(String grade, LocalDate date) {
        return grade == null ? null : daysOn(gradeGraceKey(grade), date);
    }

    /** {@code grade}'s grace days in force on the sheet's today (null: none). */
    public Integer getGradeGrace(String grade) {
        return graceFor(grade, today);
    }

    /** The policy date: a claim dated before it rounds half up, on or after it half to even (null:
     *  the sheet's today). */
    @Column(name = "policy_date")
    private LocalDate policyDate;

    /** Period numbering: from this date (null: off), while the sheet's today is on or after it, a
     *  claim opened is numbered within its period. */
    @Column(name = "period_numbering_from")
    private LocalDate periodNumberingFrom;

    /** Entry date: while set (null: off), the default date of a new claim in place of the sheet's today. */
    @Column(name = "entry_date")
    private LocalDate entryDate;

    public LocalDate getEntryDate() {
        return entryDate;
    }

    public void setEntryDate(LocalDate entryDate) {
        this.entryDate = entryDate;
    }

    /** The default date of a new claim: the entry date while set, else the sheet's today. */
    public LocalDate getDefaultClaimDate() {
        return entryDate != null ? entryDate : today;
    }

    /** Grace days: when today changes, an open period whose to-date plus these days is before the new
     *  today is closed (null: off). */
    @Column(name = "grace_days")
    private Integer graceDays;

    /** The grace days set, or null when off. */
    public Integer getGraceDays() {
        return graceDays;
    }

    public void setGraceDays(Integer graceDays) {
        this.graceDays = graceDays;
    }

    /** The fiscal year start month, 1 to 12 (null: 1). Not dated. */
    @Column(name = "fiscal_start_month")
    private Integer fiscalStartMonth;

    /** The fiscal year start month, 1 to 12 (1 unless set). */
    public int getFiscalStartMonth() {
        return fiscalStartMonth == null ? 1 : fiscalStartMonth;
    }

    public void setFiscalStartMonth(Integer fiscalStartMonth) {
        this.fiscalStartMonth = fiscalStartMonth;
    }

    /** The name, FY&lt;yyyy&gt;, of the fiscal year {@code date} falls in: named by the calendar year its first day falls in. */
    public String fiscalYearOf(LocalDate date) {
        int start = getFiscalStartMonth();
        int year = date.getMonthValue() >= start ? date.getYear() : date.getYear() - 1;
        return "FY" + year;
    }

    /** The pot: split among a balanced pool's members by share as their cuts (null: none). Not dated. */
    @Column(name = "pot")
    private BigDecimal pot;

    /** The pot set, or null when none. */
    public BigDecimal getPot() {
        return pot;
    }

    public void setPot(BigDecimal pot) {
        this.pot = pot;
    }

    /** The alert threshold (null: off): a person whose due-total crosses above it is alerted. Not dated. */
    @Column(name = "alert_threshold")
    private BigDecimal alertThreshold;

    /** The alert threshold set, or null when off. */
    public BigDecimal getAlertThreshold() {
        return alertThreshold;
    }

    public void setAlertThreshold(BigDecimal alertThreshold) {
        this.alertThreshold = alertThreshold;
    }

    /** The escalation gap in whole days (null: off): reminding a claim whose previous reminder was at
     *  least that many days before the sheet's today escalates it, once per claim ever. Not dated. */
    @Column(name = "escalate_after")
    private Integer escalateAfter;

    /** The escalation gap in days, or null when off. */
    public Integer getEscalateAfter() {
        return escalateAfter;
    }

    public void setEscalateAfter(Integer escalateAfter) {
        this.escalateAfter = escalateAfter;
    }

    /** The proof kinds (null: none), comma separated: while set, a claim above the proof threshold
     *  needs at least one proof of each before it can be settled or approved. Not dated. */
    @Column(name = "proof_kinds")
    private String proofKinds;

    /** The proof kinds, comma separated, or null when none. */
    public String getProofKinds() {
        return proofKinds;
    }

    public void setProofKinds(String proofKinds) {
        this.proofKinds = proofKinds;
    }

    /** The proof kinds as a list (empty when none). */
    public java.util.List<String> proofKindList() {
        return proofKinds == null || proofKinds.isEmpty() ? java.util.List.of()
                : java.util.List.of(proofKinds.split(","));
    }

    /** The default grade (null: A): the grade the quick-add bar gives a new person and an import line
     *  with a blank grade takes. Not dated. */
    @Column(name = "default_grade")
    private String defaultGrade;

    /** The default grade as stored, or null when blank (A). */
    public String getDefaultGrade() {
        return defaultGrade;
    }

    public void setDefaultGrade(String defaultGrade) {
        this.defaultGrade = defaultGrade;
    }

    /** The grade a new person takes when none is given: the default grade, or A when blank or retired. */
    public String defaultGradeOrA() {
        return defaultGrade == null || defaultGrade.isEmpty() || isGradeRetired(defaultGrade) ? "A" : defaultGrade;
    }

    /** The review SLA in whole days (null: none): a REVIEW claim whose review day plus this many days
     *  is before the sheet's today is review-late. Not dated. */
    @Column(name = "review_sla")
    private Integer reviewSla;

    /** The review SLA in days, or null when none. */
    public Integer getReviewSla() {
        return reviewSla;
    }

    public void setReviewSla(Integer reviewSla) {
        this.reviewSla = reviewSla;
    }

    /** The sheet's pending SLA in whole days (null: none): a PENDING claim whose pending day plus it
     *  is before the sheet's today is pending-late. Not dated. */
    @Column(name = "pending_sla")
    private Integer pendingSla;

    public Integer getPendingSla() {
        return pendingSla;
    }

    public void setPendingSla(Integer pendingSla) {
        this.pendingSla = pendingSla;
    }

    /** The most OPEN or PENDING claims a person may have (null: none): opening one more is refused.
     *  Not dated. */
    @Column(name = "max_open")
    private Integer maxOpen;

    /** The maximum of open claims per person, or null when none. */
    public Integer getMaxOpen() {
        return maxOpen;
    }

    public void setMaxOpen(Integer maxOpen) {
        this.maxOpen = maxOpen;
    }

    /** The score thresholds, whole numbers (null: blank). Not dated. While both are set each person
     *  shows a band: HIGH at or above the high one, MID at or above the mid one, else LOW. */
    @Column(name = "score_mid")
    private Integer scoreMid;

    @Column(name = "score_high")
    private Integer scoreHigh;

    public Integer getScoreMid() {
        return scoreMid;
    }

    public void setScoreMid(Integer scoreMid) {
        this.scoreMid = scoreMid;
    }

    public Integer getScoreHigh() {
        return scoreHigh;
    }

    public void setScoreHigh(Integer scoreHigh) {
        this.scoreHigh = scoreHigh;
    }

    /** The score log switch: while on, a change of the sheet's today writes one SCORE line per person
     *  before its SNAPSHOT lines. Not dated. */
    @Column(name = "score_log", nullable = false)
    private boolean scoreLog;

    public boolean isScoreLog() {
        return scoreLog;
    }

    public void setScoreLog(boolean scoreLog) {
        this.scoreLog = scoreLog;
    }

    /** The parent sheet's id (null: none): its rates stand in where this sheet has none. Not dated. */
    @Column(name = "parent")
    private String parent;

    /** The parent sheet's id, or null when none. */
    public String getParent() {
        return parent;
    }

    public void setParent(String parent) {
        this.parent = parent;
    }

    /** The sheet this one was cloned from (null: not a clone): where a grade has no rate in force here
     *  nor on the parents, that sheet's rate stands in. */
    @Column(name = "cloned_from")
    private String clonedFrom;

    public String getClonedFrom() {
        return clonedFrom;
    }

    public void setClonedFrom(String clonedFrom) {
        this.clonedFrom = clonedFrom;
    }

    /** The late percent a sheet starts with. */
    public static final BigDecimal DEFAULT_LATE_PCT = new BigDecimal("0.00");

    /** The terms a sheet starts with. */
    public static final int DEFAULT_TERMS = 14;

    /** The floor a sheet starts with. */
    public static final BigDecimal DEFAULT_FLOOR = new BigDecimal("1.00");

    protected Sheet() {
    }

    /** A new sheet: its today starts as the real date. */
    public Sheet(String id, LocalDate today) {
        this.id = id;
        this.today = today;
    }

    public String getId() {
        return id;
    }

    public LocalDate getToday() {
        return today;
    }

    public void setToday(LocalDate today) {
        this.today = today;
    }

    /** Record {@code key}'s {@code value} (text; null: none) in force from {@code from}, keeping the
     *  values already recorded; a value already recorded from that date is replaced. */
    public void recordSetting(String key, LocalDate from, String value) {
        settings.removeIf(v -> v.getKey().equals(key) && java.util.Objects.equals(v.getFrom(), from));
        settings.add(new SheetSetting(key, from, value));
    }

    /** The text value of {@code key} in force on {@code date}: the one with the latest from-date on or
     *  before it; null when none is recorded by then (or the one in force is none). */
    private String valueOn(String key, LocalDate date) {
        SheetSetting best = null;
        for (SheetSetting v : settings) {
            if (!v.getKey().equals(key) || (v.getFrom() != null && v.getFrom().isAfter(date))) {
                continue;
            }
            if (best == null || (v.getFrom() != null && (best.getFrom() == null || v.getFrom().isAfter(best.getFrom())))) {
                best = v;
            }
        }
        return best == null ? null : best.getValue();
    }

    private BigDecimal moneyOn(String key, LocalDate date) {
        String v = valueOn(key, date);
        return v == null || v.isBlank() ? null : new BigDecimal(v).setScale(2);
    }

    private Integer daysOn(String key, LocalDate date) {
        String v = valueOn(key, date);
        return v == null || v.isBlank() ? null : Integer.valueOf(v.trim());
    }

    /** The clerk limit in force on the sheet's today (null: no limit). */
    public BigDecimal getClerkLimit() {
        return moneyOn(CLERK_LIMIT, today);
    }

    /** The key of {@code grade}'s own clerk limit. */
    public static String gradeClerkLimitKey(String grade) {
        return CLERK_LIMIT + "-" + grade;
    }

    /** {@code grade}'s own clerk limit in force on the sheet's today (null: none). */
    public BigDecimal getGradeClerkLimit(String grade) {
        return grade == null ? null : moneyOn(gradeClerkLimitKey(grade), today);
    }

    /** The clerk limit in force on the sheet's today for a person of {@code grade}: the grade's own
     *  when one is set, else the sheet's (null: no limit). */
    public BigDecimal clerkLimitFor(String grade) {
        return clerkLimitFor(grade, today);
    }

    /** The clerk limit in force on {@code date} for a person of {@code grade}: the grade's own when one
     *  is set then, else the sheet's (null: no limit). */
    public BigDecimal clerkLimitFor(String grade, LocalDate date) {
        BigDecimal own = grade == null ? null : moneyOn(gradeClerkLimitKey(grade), date);
        return own != null ? own : moneyOn(CLERK_LIMIT, date);
    }

    /** The cap in force on the sheet's today (null: no cap). */
    public BigDecimal getCap() {
        return capOn(today);
    }

    /** The cap in force on {@code date} (null: no cap). */
    public BigDecimal capOn(LocalDate date) {
        return moneyOn(CAP, date);
    }

    /** The proof threshold in force on {@code date} (null: none). */
    public BigDecimal proofThresholdOn(LocalDate date) {
        return moneyOn(PROOF_THRESHOLD, date);
    }

    /** The key of {@code grade}'s own proof threshold. */
    public static String gradeProofKey(String grade) {
        return PROOF_THRESHOLD + "-" + grade;
    }

    /** {@code grade}'s own proof threshold in force on {@code date} (null: none). */
    public BigDecimal gradeProofThresholdOn(String grade, LocalDate date) {
        return grade == null ? null : moneyOn(gradeProofKey(grade), date);
    }

    /** {@code grade}'s own proof threshold in force on the sheet's today (null: none). */
    public BigDecimal getGradeProofThreshold(String grade) {
        return gradeProofThresholdOn(grade, today);
    }

    /** The proof threshold in force for a claim of {@code grade} dated {@code date}: the grade's own
     *  when one is set, else the sheet's (null: none). */
    public BigDecimal proofThresholdFor(String grade, LocalDate date) {
        BigDecimal own = gradeProofThresholdOn(grade, date);
        return own != null ? own : proofThresholdOn(date);
    }

    /** The proof threshold in force on the sheet's today (null: none). */
    public BigDecimal getProofThreshold() {
        return proofThresholdOn(today);
    }

    /** The note threshold in force on {@code date} (null: none). */
    public BigDecimal noteThresholdOn(LocalDate date) {
        return moneyOn(NOTE_THRESHOLD, date);
    }

    /** The review threshold in force on {@code date} (null: none). */
    public BigDecimal reviewThresholdOn(LocalDate date) {
        return moneyOn(REVIEW_THRESHOLD, date);
    }

    /** The review threshold in force on the sheet's today (null: none). */
    public BigDecimal getReviewThreshold() {
        return reviewThresholdOn(today);
    }

    /** The note threshold in force on the sheet's today (null: none). */
    public BigDecimal getNoteThreshold() {
        return noteThresholdOn(today);
    }

    /** The rounding mode in force on {@code date}, half-up or half-even (null: none, rounding by the
     *  policy date). */
    public String roundingOn(LocalDate date) {
        String v = valueOn(ROUNDING, date);
        return v == null || v.isBlank() ? null : v.trim();
    }

    /** The rounding mode in force on the sheet's today (null: none). */
    public String getRounding() {
        return roundingOn(today);
    }

    /** The rounding mode in force on {@code date} as a {@link java.math.RoundingMode} (null: none). */
    public java.math.RoundingMode roundingModeOn(LocalDate date) {
        String v = roundingOn(date);
        if (HALF_UP.equals(v)) {
            return java.math.RoundingMode.HALF_UP;
        }
        if (HALF_EVEN.equals(v)) {
            return java.math.RoundingMode.HALF_EVEN;
        }
        return null;
    }

    /** The floor in force on {@code date} (the starting 1.00 before any is recorded). */
    public BigDecimal floorOn(LocalDate date) {
        BigDecimal v = moneyOn(FLOOR, date);
        return v == null ? DEFAULT_FLOOR : v;
    }

    /** The floor in force on the sheet's today. */
    public BigDecimal getFloor() {
        return floorOn(today);
    }

    /** The sheet's terms in force on {@code date} (the starting 14 before any is recorded). */
    public int termsOn(LocalDate date) {
        Integer v = daysOn(TERMS, date);
        return v == null ? DEFAULT_TERMS : v;
    }

    /** The sheet's terms in force on the sheet's today. */
    public int getTerms() {
        return termsOn(today);
    }

    /** {@code grade}'s own terms in force on the sheet's today (null: none, it uses the sheet's terms). */
    public Integer getGradeTerms(String grade) {
        return daysOn(gradeTermsKey(grade), today);
    }

    /** The terms in force for {@code grade} on {@code date}: its own then, or else the sheet's then. */
    public int termsFor(String grade, LocalDate date) {
        Integer own = grade == null ? null : daysOn(gradeTermsKey(grade), date);
        return own != null ? own : termsOn(date);
    }

    /** The late percent in force on {@code date} (the starting 0.00 before any is recorded). */
    public BigDecimal latePctOn(LocalDate date) {
        BigDecimal v = moneyOn(LATE_PCT, date);
        return v == null ? DEFAULT_LATE_PCT : v;
    }

    /** The late percent in force on the sheet's today. */
    public BigDecimal getLatePct() {
        return latePctOn(today);
    }

    /** The policy date set, or null when blank. */
    public LocalDate getPolicyDate() {
        return policyDate;
    }

    public void setPolicyDate(LocalDate policyDate) {
        this.policyDate = policyDate;
    }

    /** The policy date in force: the one set, else the sheet's today. */
    public LocalDate getPeriodNumberingFrom() {
        return periodNumberingFrom;
    }

    public void setPeriodNumberingFrom(LocalDate periodNumberingFrom) {
        this.periodNumberingFrom = periodNumberingFrom;
    }

    /** Whether a claim opened now is numbered within its period: the setting is a date and the
     *  sheet's today is on or after it. */
    public boolean periodNumberingOn() {
        return periodNumberingFrom != null && !today.isBefore(periodNumberingFrom);
    }

    /** Archived by a steward: everything stays visible and every change is refused. */
    @Column(nullable = false)
    private boolean archived;

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    /** The number of the sheet's last bulk-settle batch; null when there has been none. */
    @Column(name = "last_batch")
    private Integer lastBatch;

    public Integer getLastBatch() {
        return lastBatch;
    }

    public void setLastBatch(Integer lastBatch) {
        this.lastBatch = lastBatch;
    }

    public LocalDate policyDateInForce() {
        return policyDate != null ? policyDate : today;
    }

    /** A copy of this sheet under {@code id}, for a clone: its today, settings, holidays, tags, void
     *  reasons, templates, pools and other settings (not archived; no pool members yet, see
     *  {@link #copyPoolMembersFrom}). */
    public Sheet cloneAs(String id) {
        Sheet copy = new Sheet(id, today);
        settings.forEach(s -> copy.settings.add(new SheetSetting(s.getKey(), s.getFrom(), s.getValue())));
        if (policyVersions != null) {
            policyVersions.forEach(v -> copy.policyVersions.add(new PolicyVersion(v.getFrom(), v.getKey(), v.getValue())));
        }
        copy.holidays.addAll(holidays);
        if (tags != null) {
            copy.tags.addAll(tags);
        }
        if (voidReasons != null) {
            copy.voidReasons.addAll(voidReasons);
        }
        if (addedGrades != null) {
            copy.addedGrades.addAll(addedGrades);
        }
        if (retiredGrades != null) {
            copy.retiredGrades.addAll(retiredGrades);
        }
        getTemplates().forEach(t -> copy.templates.add(new ClaimTemplate(t.getName(), t.getAmount(), t.getNote())));
        getPools().forEach(p -> copy.pools.add(new Pool(p.getName(), p.getSeq())));
        copy.policyDate = policyDate;
        copy.periodNumberingFrom = periodNumberingFrom;
        copy.entryDate = entryDate;
        copy.graceDays = graceDays;
        copy.pot = pot;
        copy.alertThreshold = alertThreshold;
        copy.escalateAfter = escalateAfter;
        copy.reviewSla = reviewSla;
        copy.pendingSla = pendingSla;
        copy.maxOpen = maxOpen;
        copy.scoreMid = scoreMid;
        copy.scoreHigh = scoreHigh;
        copy.scoreLog = scoreLog;
        copy.proofKinds = proofKinds;
        copy.defaultGrade = defaultGrade;
        copy.fiscalStartMonth = fiscalStartMonth;
        copy.parent = parent;
        copy.clonedFrom = this.id;
        copy.lastBatch = lastBatch;
        return copy;
    }

    /** Copy {@code from}'s pool members onto this sheet, each person's membership mapped to the person
     *  of {@code personIds} (by their id on {@code from}). */
    public void copyPoolMembersFrom(Sheet from, java.util.Map<Long, Long> personIds) {
        if (poolMembers == null) {
            poolMembers = new ArrayList<>();
        }
        if (from.poolMembers == null) {
            return;
        }
        for (PoolMember m : from.poolMembers) {
            PoolMember copy = m.getMemberPool() != null
                    ? PoolMember.ofPool(m.getPool(), m.getMemberPool(), m.getShare(), m.getSeq())
                    : new PoolMember(m.getPool(), personIds.get(m.getPersonId()), m.getShare(), m.getSeq());
            poolMembers.add(copy.dated(m.getFrom(), m.getTo()));
        }
    }
}
