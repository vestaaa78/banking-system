package banking.concurrency;

public record CombinedReport(
        ReportSection<RequestStatistics> statistics,
        ReportSection<BankSnapshot> bank
) {
    public void print() {
        System.out.println("\n========== ИТОГОВЫЙ ОТЧЁТ ==========");

        System.out.println("\n--- Статистика заявок ---");

        if (statistics.isAvailable()) {
            RequestStatistics s = statistics.value();

            System.out.println("Получено: " + s.received());
            System.out.println("Принято: " + s.accepted());
            System.out.println("Успешно: " + s.successful());
            System.out.println("Бизнес-отказы: " + s.businessRejected());
            System.out.println("Технические ошибки: " + s.technicalErrors());
            System.out.println("Отказы из-за перегрузки: " + s.overloadRejected());
            System.out.println("Ожидают выполнения: " + s.pending());
        } else {
            System.out.println(
                    "СТАТИСТИКА НЕДОСТУПНА: " + statistics.error()
            );
        }

        System.out.println("\n--- Состояние банковских счетов ---");

        if (bank.isAvailable()) {
            BankSnapshot b = bank.value();

            for (AccountBalance account : b.accounts()) {
                System.out.printf(
                        "%s | %s | %.2f%n",
                        account.accountNumber(),
                        account.owner(),
                        account.balance()
                );
            }

            System.out.printf(
                    "Общий баланс: %.2f%n",
                    b.totalBalance()
            );

            System.out.printf(
                    "Ожидаемый баланс: %.2f%n",
                    b.expectedBalance()
            );

            System.out.println(
                    "Банковский инвариант: "
                            + (b.invariantCorrect() ? "OK" : "НАРУШЕН")
            );

        } else {
            System.out.println(
                    "СОСТОЯНИЕ СЧЕТОВ НЕДОСТУПНО: " + bank.error()
            );
        }

        if (!statistics.isAvailable() || !bank.isAvailable()) {
            System.out.println("\nОТЧЁТ НЕПОЛНЫЙ: один из источников недоступен.");
        } else {
            System.out.println("\nОТЧЁТ ПОЛНЫЙ.");
        }

        System.out.println("====================================");
    }
}