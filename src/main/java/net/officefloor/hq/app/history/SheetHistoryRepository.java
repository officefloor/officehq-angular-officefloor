package net.officefloor.hq.app.history;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SheetHistoryRepository extends JpaRepository<SheetHistory, Long> {

    /** The sheet's state last held on a day on or before {@code date}, if any. */
    Optional<SheetHistory> findFirstBySheetIdAndHeldOnLessThanEqualOrderByIdDesc(String sheetId, LocalDate date);
}
