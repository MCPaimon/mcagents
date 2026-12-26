package io.github.mcpaimon.mcagents.common.central;

import com.sun.net.httpserver.HttpServer;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.common.central.CentralHttpClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** How keys are saved and removed on the central server, which refuses a blank key. */
class CentralAgentDatabaseTest {

    private final List<String> calls = new CopyOnWriteArrayList<>();
    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        this.server.createContext("/", exchange -> {
            this.calls.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        this.server.start();
    }

    @AfterEach
    void stop() {
        this.server.stop(0);
    }

    @Test
    void aBlankKeyDeletesTheStoredOne() {
        Account account = new Account("player", UUID.randomUUID());
        CentralAgentDatabase database = new CentralAgentDatabase(new CentralHttpClient(
                "http://127.0.0.1:" + this.server.getAddress().getPort(), "token", Duration.ofSeconds(5)));

        database.saveKey(account, 1, "encrypted").join();
        database.saveKey(account, 1, "").join();
        database.close().join();

        assertEquals(List.of("POST /api/mcagents/accounts",
                "DELETE /api/mcagents/accounts?account_type=player&account_uuid=" + account.uuid() + "&platform_id=1"), this.calls);
    }
}
