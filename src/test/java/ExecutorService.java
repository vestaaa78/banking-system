//
//import java.util.concurrent.*;
//
//public class ExecutorService {
//
//    public static void main(String[] args)
//            throws InterruptedException {
//
//        int clients = 5;
//        int attemptsPerClient = 200;
//
//        ExecutorService executor =
//                Executors.newFixedThreadPool(clients);
//
//        CountDownLatch latch =
//                new CountDownLatch(clients);
//
//        for (int i = 0; i < clients; i++) {
//
//            executor.submit(() -> {
//                try {
//                    for (int j = 0; j < attemptsPerClient; j++) {
//
//                    }
//                } finally {
//                    latch.countDown();
//                }
//            });
//        }
//
//        latch.await();
//
//        executor.shutdown();
//
//        if (!executor.awaitTermination(
//                30, TimeUnit.SECONDS)) {
//
//            executor.shutdownNow();
//        }
//
//        System.out.println("Simulation finished");
//    }
//}
