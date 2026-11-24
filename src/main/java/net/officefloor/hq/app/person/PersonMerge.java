package net.officefloor.hq.app.person;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** A merge of one person into another, kept so the last merge into a person can be undone by the
 *  steward who made it on the same sheet-today: the claims that moved, the merged person's own aliases
 *  and the names added to the other's aliases. */
@Entity
@Table(name = "person_merge")
public class PersonMerge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(name = "from_id", nullable = false)
    private Long fromId;

    @Column(name = "into_id", nullable = false)
    private Long intoId;

    @Column(name = "made_by", nullable = false)
    private String madeBy;

    @Column(name = "made_on", nullable = false)
    private LocalDate madeOn;

    @Column(name = "claim_ids", nullable = false)
    private String claimIds;

    @Column(name = "own_aliases", nullable = false)
    private String ownAliases;

    @Column(name = "added_aliases", nullable = false)
    private String addedAliases;

    @Column(nullable = false)
    private boolean undone;

    protected PersonMerge() {
    }

    public PersonMerge(String sheetId, Long fromId, Long intoId, String madeBy, LocalDate madeOn,
            List<Long> claimIds, List<String> ownAliases, List<String> addedAliases) {
        this.sheetId = sheetId;
        this.fromId = fromId;
        this.intoId = intoId;
        this.madeBy = madeBy;
        this.madeOn = madeOn;
        this.claimIds = String.join(",", claimIds.stream().map(String::valueOf).toList());
        this.ownAliases = String.join("\n", ownAliases);
        this.addedAliases = String.join("\n", addedAliases);
    }

    private static List<String> lines(String s) {
        return s == null || s.isEmpty() ? List.of() : Arrays.asList(s.split("\n"));
    }

    public Long getFromId() {
        return fromId;
    }

    public Long getIntoId() {
        return intoId;
    }

    public String getMadeBy() {
        return madeBy;
    }

    public LocalDate getMadeOn() {
        return madeOn;
    }

    public List<Long> getClaimIds() {
        return claimIds == null || claimIds.isEmpty() ? List.of()
                : Arrays.stream(claimIds.split(",")).map(Long::valueOf).toList();
    }

    public List<String> getOwnAliases() {
        return lines(ownAliases);
    }

    public List<String> getAddedAliases() {
        return lines(addedAliases);
    }

    public boolean isUndone() {
        return undone;
    }

    public void markUndone() {
        this.undone = true;
    }
}
