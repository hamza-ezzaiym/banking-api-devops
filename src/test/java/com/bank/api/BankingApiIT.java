package com.bank.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Tests de bout en bout : HTTP réel et vraie base MySQL. */
@Testcontainers
@AutoConfigureMetrics
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {"app.api-user=test", "app.api-password=secret", "management.server.port=0"})
class BankingApiIT {
    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired TestRestTemplate anonymous;
    @LocalManagementPort int managementPort;
    TestRestTemplate http;

    @BeforeEach
    void authenticate() {
        http = anonymous.withBasicAuth("test", "secret");
    }

    @Test
    void transferMovesMoney() {
        String a = open("100.00");
        String b = open("0.00");
        assertThat(transfer(key(), a, b, "30.50").getStatusCode().value()).isEqualTo(201);
        assertBalance(a, "69.50");
        assertBalance(b, "30.50");
        assertThat(http.getForObject("/api/v1/accounts/" + b + "/transfers", Object[].class)).hasSize(1);
    }

    @Test
    void rejectedTransfersLeaveBalancesUntouched() {
        String a = open("10.00");
        String b = open("0.00");
        assertThat(transfer(key(), a, b, "10.01").getStatusCode().value()).isEqualTo(422);
        assertThat(transfer(key(), a, b, "-5").getStatusCode().value()).isEqualTo(400);
        assertThat(transfer(key(), a, b, "0.001").getStatusCode().value()).isEqualTo(400);
        assertThat(transfer(key(), a, a, "1").getStatusCode().value()).isEqualTo(422);
        assertThat(transfer(key(), a, UUID.randomUUID().toString(), "1").getStatusCode().value()).isEqualTo(404);
        assertBalance(a, "10.00");
    }

    @Test
    void sameKeyIsExecutedOnlyOnceEvenInParallel() throws Exception {
        String a = open("100.00");
        String b = open("0.00");
        String key = key();
        var ids = parallel(10, i -> transfer(key, a, b, "10").getBody().get("id"));
        assertThat(ids.stream().distinct()).hasSize(1);
        assertBalance(a, "90.00");
        assertThat(transfer(key, a, b, "11").getStatusCode().value()).isEqualTo(409);
    }

    @Test
    void crossedConcurrentTransfersNeitherLoseMoneyNorDeadlock() throws Exception {
        String a = open("1000.00");
        String b = open("1000.00");
        var statuses = parallel(60, i -> (i % 3 == 0 ? transfer(key(), b, a, "7") : transfer(key(), a, b, "5"))
                .getStatusCode().value());
        assertThat(statuses).containsOnly(201);
        assertBalance(a, "940.00"); // 1000 - 40 x 5 + 20 x 7
        assertBalance(b, "1060.00");
    }

    @Test
    void securityAndProbes() {
        assertThat(anonymous.getForEntity("/api/v1/accounts/" + key(), String.class).getStatusCode().value())
                .isEqualTo(401);
        String management = "http://localhost:" + managementPort + "/actuator";
        assertThat(anonymous.getForEntity(management + "/health/readiness", String.class).getStatusCode().value())
                .isEqualTo(200);
        assertThat(anonymous.getForObject(management + "/prometheus", String.class)).contains("jvm_memory_used_bytes");
    }

    private interface Task<T> { T run(int i); }

    private <T> java.util.List<T> parallel(int n, Task<T> task) throws Exception {
        try (var pool = Executors.newFixedThreadPool(10)) {
            var calls = IntStream.range(0, n).<Callable<T>>mapToObj(i -> () -> task.run(i)).toList();
            var results = new java.util.ArrayList<T>();
            for (var future : pool.invokeAll(calls)) {
                results.add(future.get());
            }
            return results;
        }
    }

    private static String key() { return UUID.randomUUID().toString(); }

    private String open(String balance) {
        return (String) http.postForObject(
                "/api/v1/accounts", Map.of("owner", "Test", "initialBalance", balance), Map.class).get("id");
    }

    @SuppressWarnings("rawtypes")
    private ResponseEntity<Map> transfer(String key, String source, String target, String amount) {
        var headers = new HttpHeaders();
        headers.set("Idempotency-Key", key);
        var body = Map.of("sourceId", source, "targetId", target, "amount", amount);
        return http.postForEntity("/api/v1/transfers", new HttpEntity<>(body, headers), Map.class);
    }

    private void assertBalance(String id, String expected) {
        var balance = http.getForObject("/api/v1/accounts/" + id, Map.class).get("balance").toString();
        assertThat(new BigDecimal(balance)).isEqualByComparingTo(expected);
    }
}
