
package banking.infrastructure.persistence;

import banking.domain.AccountNumber;
import banking.domain.BankAccount;
import banking.domain.DebitAccount;
import banking.ports.AccountRepository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcAccountRepository implements AccountRepository {

    private final DatabaseConnection databaseConnection;

    public JdbcAccountRepository(DatabaseConnection databaseConnection) {
        if (databaseConnection == null) {
            throw new IllegalArgumentException(
                    "DatabaseConnection cannot be null"
            );
        }

        this.databaseConnection = databaseConnection;
    }

    @Override
    public void save(BankAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Account cannot be null");
        }

        String sql = """
                INSERT INTO accounts
                    (account_number, owner, account_type, balance, closed)
                VALUES (?, ?, ?, ?, FALSE)
                ON CONFLICT (account_number)
                DO UPDATE SET
                    owner = EXCLUDED.owner,
                    account_type = EXCLUDED.account_type,
                    balance = EXCLUDED.balance,
                    closed = FALSE
                """;

        try (Connection connection = databaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, account.getNumber().value());
            statement.setString(2, account.getOwner());
            statement.setString(3, getAccountType(account));
            statement.setBigDecimal(
                    4,
                    BigDecimal.valueOf(account.getBalance())
            );

            statement.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Failed to save account", e);
        }
    }

    @Override
    public Optional<BankAccount> findById(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException(
                    "Account number cannot be null"
            );
        }

        String sql = """
                SELECT account_number, owner, account_type, balance
                FROM accounts
                WHERE account_number = ?
                  AND closed = FALSE
                """;

        try (Connection connection = databaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, number.value());

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return Optional.of(mapRowToAccount(resultSet));
                }

                return Optional.empty();
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to find account", e);
        }
    }

    @Override
    public boolean existsById(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException(
                    "Account number cannot be null"
            );
        }

        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM accounts
                    WHERE account_number = ?
                      AND closed = FALSE
                )
                """;

        try (Connection connection = databaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, number.value());

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }

        } catch (SQLException e) {
            throw new RuntimeException(
                    "Failed to check account existence", e
            );
        }
    }

    @Override
    public boolean deleteById(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException(
                    "Account number cannot be null"
            );
        }

        String sql = """
                UPDATE accounts
                SET closed = TRUE
                WHERE account_number = ?
                  AND closed = FALSE
                """;

        try (Connection connection = databaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, number.value());

            return statement.executeUpdate() > 0;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to close account", e);
        }
    }

    @Override
    public List<BankAccount> findAll() {
        String sql = """
                SELECT account_number, owner, account_type, balance
                FROM accounts
                WHERE closed = FALSE
                ORDER BY id
                """;

        List<BankAccount> accounts = new ArrayList<>();

        try (Connection connection = databaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                accounts.add(mapRowToAccount(resultSet));
            }

            return accounts;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to retrieve accounts", e);
        }
    }

    @Override
    public int size() {
        String sql = """
                SELECT COUNT(*)
                FROM accounts
                WHERE closed = FALSE
                """;

        try (Connection connection = databaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            if (resultSet.next()) {
                return resultSet.getInt(1);
            }

            return 0;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to count accounts", e);
        }
    }

    private BankAccount mapRowToAccount(ResultSet resultSet)
            throws SQLException {

        AccountNumber number = new AccountNumber(
                resultSet.getString("account_number")
        );

        String owner = resultSet.getString("owner");

        double balance = resultSet
                .getBigDecimal("balance")
                .doubleValue();

        String accountType = resultSet.getString("account_type");

        return switch (accountType) {
            case "DEBIT", "DebitAccount" ->
                    new DebitAccount(number, owner, balance);

            default -> throw new IllegalArgumentException(
                    "Unknown account type: " + accountType
            );
        };
    }

    private String getAccountType(BankAccount account) {
        if (account instanceof DebitAccount) {
            return "DEBIT";
        }

        throw new IllegalArgumentException(
                "Unsupported account type: "
                        + account.getClass().getSimpleName()
        );
    }
}
