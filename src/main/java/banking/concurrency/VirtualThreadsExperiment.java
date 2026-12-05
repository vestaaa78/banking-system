package banking.concurrency;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class VirtualThreadsExperiment {

    private static final int TASK_COUNT = 1_000;
    private static final int FIXED_POOL_SIZE = 50;
    private static final long IO_DELAY_MS = 100;

    public static void run() {
        System.out.println("\n========== VIRTUAL THREADS EXPERIMENT ==========");

        long fixedTime = runFixedPool();

        long virtualTime = runVirtualThreads();

        System.out.println("\n--- Результаты эксперимента ---");

        System.out.println("Количество задач: " + TASK_COUNT);
        System.out.println("Размер fixed pool: " + FIXED_POOL_SIZE);
        System.out.println("Задержка одной задачи: " + IO_DELAY_MS + " мс");

        System.out.printf(
                "Fixed pool: %.2f сек.%n",
                fixedTime / 1000.0
        );

        System.out.printf(
                "Virtual threads: %.2f сек.%n",
                virtualTime / 1000.0
        );

        if (virtualTime > 0) {
            System.out.printf(
                    "Ускорение: %.2f раз.%n",
                    (double) fixedTime / virtualTime
            );
        }

        System.out.println("================================================");
    }

    private static long runFixedPool() {
        ExecutorService executor =
                Executors.newFixedThreadPool(FIXED_POOL_SIZE);

        return executeTasks(executor);
    }

    private static long runVirtualThreads() {
        ExecutorService executor =
                Executors.newVirtualThreadPerTaskExecutor();

        return executeTasks(executor);
    }

    private static long executeTasks(ExecutorService executor) {
        List<Future<?>> futures = new ArrayList<>();

        long start = System.nanoTime();

        try {
            for (int i = 0; i < TASK_COUNT; i++) {
                futures.add(executor.submit(() -> {
                    try {
                        Thread.sleep(IO_DELAY_MS);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();

                        throw new RuntimeException(
                                "Задача была прервана",
                                exception
                        );
                    }
                }));
            }

            executor.shutdown();

            for (Future<?> future : futures) {
                future.get();
            }

            if (!executor.awaitTermination(1, TimeUnit.MINUTES)) {
                throw new IllegalStateException(
                        "Эксперимент не завершился вовремя"
                );
            }

            return TimeUnit.NANOSECONDS.toMillis(
                    System.nanoTime() - start
            );

        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();

            throw new RuntimeException(
                    "Эксперимент был прерван",
                    exception
            );

        } catch (java.util.concurrent.ExecutionException exception) {
            executor.shutdownNow();

            throw new RuntimeException(
                    "Одна из задач завершилась ошибкой",
                    exception.getCause()
            );

        } catch (RuntimeException exception) {
            executor.shutdownNow();
            throw exception;
        }
    }
}