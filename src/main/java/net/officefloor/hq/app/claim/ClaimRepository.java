package net.officefloor.hq.app.claim;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    /** The largest claim key yet given (0: none): a claim added later has a larger one. */
    @Query(value = "SELECT COALESCE(MAX(id), 0) FROM claim", nativeQuery = true)
    long maxKey();

    /** A sheet's claims, newest first. */
    List<Claim> findBySheetIdOrderByIdDesc(String sheetId);

    /** A sheet's claims as listed: each person's newest (or most recently moved to them) first. */
    List<Claim> findBySheetIdOrderByListedDescIdDesc(String sheetId);

    /** List the claim as the newest of its person: give it the next listing key. */
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE claim SET listed = NEXT VALUE FOR claim_listed_seq WHERE id = :id", nativeQuery = true)
    int relist(@Param("id") Long id);

    /** A person's claims, newest first. */
    List<Claim> findBySheetIdAndPersonIdOrderByIdDesc(String sheetId, Long personId);

    /** The sheet's claims given {@code number} (a number is never reused, so at most one). */
    List<Claim> findBySheetIdAndNumber(String sheetId, String number);

    /** The sheet's claims carrying {@code ref}, compared without regard to case. */
    List<Claim> findBySheetIdAndRefIgnoreCase(String sheetId, String ref);

    Optional<Claim> findByIdAndSheetId(Long id, String sheetId);
}
