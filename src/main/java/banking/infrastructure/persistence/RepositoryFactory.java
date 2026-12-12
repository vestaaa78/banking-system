
package banking.infrastructure.persistence;

import banking.ports.AccountRepository;

public class RepositoryFactory {

    public static AccountRepository createRepository(
            String storageType,
            DatabaseConnection databaseConnection
    ) {

        if ("JPA".equalsIgnoreCase(storageType)) {
            return new JpaAccountRepository();
        }

        if ("JDBC".equalsIgnoreCase(storageType)) {
            return new JdbcAccountRepository(databaseConnection);
        }

        throw new IllegalArgumentException(
                "Unknown storage type: " + storageType
        );
    }
}
