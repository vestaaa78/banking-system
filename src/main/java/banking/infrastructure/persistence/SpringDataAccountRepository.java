package banking.infrastructure.persistence;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SpringDataAccountRepository
        extends JpaRepository<AccountEntity, Long> {

    Optional<AccountEntity> findByAccountNumber(String number);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a FROM AccountEntity a
            WHERE a.accountNumber = :number
            """)
    Optional<AccountEntity> findByAccountNumberForUpdate(
            @Param("number") String number
    );
}