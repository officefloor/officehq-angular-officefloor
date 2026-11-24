package net.officefloor.hq.app.period;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** A rollover made on a sheet: the periods it generated and the opening balances it set, so it can be undone. */
@Entity
@Table(name = "rollover")
public class Rollover {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sheet_id", nullable = false)
    private String sheetId;

    @Column(nullable = false)
    private String fy;

    @Column(name = "made_by", nullable = false)
    private String madeBy;

    @Column(name = "made_on", nullable = false)
    private LocalDate madeOn;

    @Column(nullable = false)
    private boolean undone;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "rollover_period", joinColumns = @JoinColumn(name = "rollover_id"))
    @Column(name = "period_id", nullable = false)
    private List<Long> periodIds = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "rollover_opening", joinColumns = @JoinColumn(name = "rollover_id"))
    private List<Opening> openings = new ArrayList<>();

    /** An opening balance the rollover added to a person's figure for a period. */
    @Embeddable
    public static class Opening {

        @Column(name = "period_id", nullable = false)
        private Long periodId;

        @Column(name = "person_id", nullable = false)
        private Long personId;

        @Column(nullable = false)
        private BigDecimal amount;

        protected Opening() {
        }

        public Opening(long periodId, long personId, BigDecimal amount) {
            this.periodId = periodId;
            this.personId = personId;
            this.amount = amount;
        }

        public long getPeriodId() {
            return periodId;
        }

        public long getPersonId() {
            return personId;
        }

        public BigDecimal getAmount() {
            return amount;
        }
    }

    protected Rollover() {
    }

    public Rollover(String sheetId, String fy, String madeBy, LocalDate madeOn, List<Long> periodIds) {
        this.sheetId = sheetId;
        this.fy = fy;
        this.madeBy = madeBy;
        this.madeOn = madeOn;
        this.periodIds = new ArrayList<>(periodIds);
    }

    public Long getId() {
        return id;
    }

    public String getSheetId() {
        return sheetId;
    }

    public String getFy() {
        return fy;
    }

    public String getMadeBy() {
        return madeBy;
    }

    public LocalDate getMadeOn() {
        return madeOn;
    }

    public boolean isUndone() {
        return undone;
    }

    public void markUndone() {
        this.undone = true;
    }

    public List<Long> getPeriodIds() {
        return periodIds;
    }

    public List<Opening> getOpenings() {
        return openings;
    }

    public void addOpening(long periodId, long personId, BigDecimal amount) {
        openings.add(new Opening(periodId, personId, amount));
    }
}
