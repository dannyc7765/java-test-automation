package dev.dannyc.tests.support;

import static org.awaitility.Awaitility.await;

import io.qameta.allure.Allure;
import io.restassured.response.Response;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Holds every request at a barrier and releases them together. */
public final class Simultaneously {
    private Simultaneously() {
    }

    /**
     * Forces a real collision instead of hoping for one: a database lock on the contested row holds every
     * request inside the API until all of them have arrived, then lets them go at once.
     */
    public static List<Response> collide(String lockRowSql, Object rowId, int count, IntFunction<Response> request) {
        try (Connection holder = Database.connect(); PreparedStatement lock = holder.prepareStatement(lockRowSql)) {
            holder.setAutoCommit(false);
            lock.setObject(1, rowId);
            lock.execute();
            CompletableFuture<List<Response>> responses =
                    CompletableFuture.supplyAsync(() -> send(count, request), Thread::startVirtualThread);
            try {
                await().atMost(Duration.ofSeconds(20)).pollInterval(Duration.ofMillis(50))
                        .until(() -> Database.sessionsWaitingOn(holder) == count);
            } finally {
                holder.rollback();
            }
            return responses.get(40, TimeUnit.SECONDS);
        } catch (SQLException | InterruptedException | ExecutionException | TimeoutException e) {
            throw new IllegalStateException("The simultaneous requests did not complete", e);
        }
    }

    public static List<Response> send(int count, IntFunction<Response> request) {
        return send(IntStream.range(0, count).<Callable<Response>>mapToObj(i -> () -> request.apply(i)).toList());
    }

    public static List<Response> send(List<Callable<Response>> requests) {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        var threads = Thread.ofVirtual().inheritInheritableThreadLocals(false).factory();
        try (ExecutorService executor = Executors.newThreadPerTaskExecutor(threads)) {
            List<Future<Response>> futures = new ArrayList<>();
            for (Callable<Response> request : requests) {
                futures.add(executor.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return request.call();
                }));
            }
            List<Response> responses = new ArrayList<>();
            for (Future<Response> future : futures) {
                responses.add(future.get(30, TimeUnit.SECONDS));
            }
            if (Allure.getLifecycle().getCurrentTestCaseOrStep().isPresent()) {
                Allure.addAttachment("Status codes of " + responses.size() + " simultaneous requests",
                        statusCounts(responses).toString());
            }
            return responses;
        } catch (Exception e) {
            throw new IllegalStateException("A simultaneous request did not complete", e);
        }
    }

    /** For example {201=3, 402=12}. */
    public static Map<Integer, Long> statusCounts(List<Response> responses) {
        return responses.stream()
                .collect(Collectors.groupingBy(Response::statusCode, TreeMap::new, Collectors.counting()));
    }
}
