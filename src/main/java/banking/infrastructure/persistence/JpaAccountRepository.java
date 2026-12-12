
package banking.infrastructure.persistence;

import banking.domain.AccountNumber;
import banking.domain.BankAccount;
import banking.domain.DebitAccount;
import banking.ports.AccountRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JpaAccountRepository implements AccountRepository {

    private final EntityManagerFactory entityManagerFactory;

    public JpaAccountRepository() {
        this.entityManagerFactory =
                JpaConfiguration.getEntityManagerFactory();
    }

    @Override
    public void save(BankAccount account) {

        if (account == null) {
            throw new IllegalArgumentException(
                    "Account cannot be null"
            );
        }

        EntityManager em =
                entityManagerFactory.createEntityManager();

        EntityTransaction transaction = em.getTransaction();

        try {
            transaction.begin();

            String accountNumber = account.getNumber().value();

            List<AccountEntity> results = em.createQuery(
                            "SELECT a FROM AccountEntity a " +
                                    "WHERE a.accountNumber = :number",
                            AccountEntity.class
                    )
                    .setParameter("number", accountNumber)
                    .getResultList();

            AccountEntity entity;

            if (results.isEmpty()) {
                entity = new AccountEntity();

                entity.setAccountNumber(accountNumber);
                entity.setOwner(account.getOwner());
                entity.setAccountType(getAccountType(account));
                entity.setBalance(
                        BigDecimal.valueOf(account.getBalance())
                );
                entity.setClosed(false);

                em.persist(entity);

            } else {
                entity = results.get(0);

                entity.setOwner(account.getOwner());
                entity.setAccountType(getAccountType(account));
                entity.setBalance(
                        BigDecimal.valueOf(account.getBalance())
                );
                entity.setClosed(false);
            }

            transaction.commit();

        } catch (RuntimeException e) {

            if (transaction.isActive()) {
                transaction.rollback();
            }

            throw new RuntimeException(
                    "Failed to save account using JPA", e
            );

        } finally {
            em.close();
        }
    }

    @Override
    public Optional<BankAccount> findById(AccountNumber number) {

        if (number == null) {
            throw new IllegalArgumentException(
                    "Account number cannot be null"
            );
        }

        EntityManager em =
                entityManagerFactory.createEntityManager();

        try {
            List<AccountEntity> results = em.createQuery(
                            "SELECT a FROM AccountEntity a " +
                                    "WHERE a.accountNumber = :number " +
                                    "AND a.closed = false",
                            AccountEntity.class
                    )
                    .setParameter("number", number.value())
                    .getResultList();

            if (results.isEmpty()) {
                return Optional.empty();
            }

            return Optional.of(
                    mapToDomain(results.get(0))
            );

        } catch (RuntimeException e) {

            throw new RuntimeException(
                    "Failed to find account using JPA", e
            );

        } finally {
            em.close();
        }
    }

    @Override
    public boolean existsById(AccountNumber number) {

        if (number == null) {
            throw new IllegalArgumentException(
                    "Account number cannot be null"
            );
        }

        EntityManager em =
                entityManagerFactory.createEntityManager();

        try {
            Long count = em.createQuery(
                            "SELECT COUNT(a) FROM AccountEntity a " +
                                    "WHERE a.accountNumber = :number " +
                                    "AND a.closed = false",
                            Long.class
                    )
                    .setParameter("number", number.value())
                    .getSingleResult();

            return count > 0;

        } catch (RuntimeException e) {

            throw new RuntimeException(
                    "Failed to check account existence using JPA", e
            );

        } finally {
            em.close();
        }
    }

    @Override
    public boolean deleteById(AccountNumber number) {

        if (number == null) {
            throw new IllegalArgumentException(
                    "Account number cannot be null"
            );
        }

        EntityManager em =
                entityManagerFactory.createEntityManager();

        EntityTransaction transaction = em.getTransaction();

        try {
            transaction.begin();

            List<AccountEntity> results = em.createQuery(
                            "SELECT a FROM AccountEntity a " +
                                    "WHERE a.accountNumber = :number " +
                                    "AND a.closed = false",
                            AccountEntity.class
                    )
                    .setParameter("number", number.value())
                    .getResultList();

            if (results.isEmpty()) {
                transaction.commit();
                return false;
            }

            AccountEntity entity = results.get(0);

            entity.setClosed(true);

            transaction.commit();

            return true;

        } catch (RuntimeException e) {

            if (transaction.isActive()) {
                transaction.rollback();
            }

            throw new RuntimeException(
                    "Failed to close account using JPA", e
            );

        } finally {
            em.close();
        }
    }

    @Override
    public List<BankAccount> findAll() {

        EntityManager em =
                entityManagerFactory.createEntityManager();

        try {
            List<AccountEntity> entities = em.createQuery(
                    "SELECT a FROM AccountEntity a " +
                            "WHERE a.closed = false " +
                            "ORDER BY a.id",
                    AccountEntity.class
            ).getResultList();

            List<BankAccount> accounts = new ArrayList<>();

            for (AccountEntity entity : entities) {
                accounts.add(mapToDomain(entity));
            }

            return accounts;

        } catch (RuntimeException e) {

            throw new RuntimeException(
                    "Failed to retrieve accounts using JPA", e
            );

        } finally {
            em.close();
        }
    }

    @Override
    public int size() {

        EntityManager em =
                entityManagerFactory.createEntityManager();

        try {
            Long count = em.createQuery(
                    "SELECT COUNT(a) FROM AccountEntity a " +
                            "WHERE a.closed = false",
                    Long.class
            ).getSingleResult();

            return count.intValue();

        } catch (RuntimeException e) {

            throw new RuntimeException(
                    "Failed to count accounts using JPA", e
            );

        } finally {
            em.close();
        }
    }

    private BankAccount mapToDomain(AccountEntity entity) {

        AccountNumber number =
                new AccountNumber(entity.getAccountNumber());

        String owner = entity.getOwner();

        double balance =
                entity.getBalance().doubleValue();

        String accountType = entity.getAccountType();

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
                "Unsupported account type: " +
                        account.getClass().getSimpleName()
        );
    }
}
