package banking.test;

import banking.domain.AccountNumber;
import banking.domain.DebitAccount;
import banking.infrastructure.persistence.DatabaseConnection;
import banking.infrastructure.persistence.JdbcAccountRepository;
import banking.ports.AccountRepository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JdbcAccountRepositoryTest {

    @Test
    void shouldSaveAndFindAccount() {

        AccountRepository repository =
                new JdbcAccountRepository(
                        new DatabaseConnection()
                );

        AccountNumber number =
                new AccountNumber("1234567890");

        DebitAccount account =
                new DebitAccount(number, "Test User", 1000);

        repository.save(account);

        var found = repository.findById(number);

        assertTrue(found.isPresent());
        assertEquals("Test User", found.get().getOwner());
        assertEquals(1000, found.get().getBalance(), 0.01);
    }
}
