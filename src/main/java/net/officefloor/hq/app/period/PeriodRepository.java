package net.officefloor.hq.app.period;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PeriodRepository extends JpaRepository<Period, Long> {

    List<Period> findBySheetIdOrderByFromAsc(String sheetId);

    /** Lock the sheet's row until the transaction ends, so periods added at once are checked one
     *  after the other. */
    @Query(value = "SELECT id FROM sheet WHERE id = :id FOR UPDATE", nativeQuery = true)
    String lockSheet(@Param("id") String id);
}
