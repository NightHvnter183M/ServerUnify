package io.github.nighthvnter183m.serverunify.discord;

import arc.Core;
import arc.files.Fi;
import arc.util.Log;
import arc.util.serialization.Jval;
import io.github.nighthvnter183m.serverunify.moderation.BanService;
import io.github.nighthvnter183m.serverunify.moderation.DataBaseConnector;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.*;

public class DoctorBridge implements AutoCloseable {
    public record Config(String url, String server, String token) {
        public static Config load(Fi folder) {
            Fi file = folder.child("DoctorBot.json");
            if (!file.exists()) {
                file.writeString("""
                        {
                          "enabled": false,
                          "url": "",
                          "server": "pvp",
                          "token": ""
                        }
                        """);
                return null;
            }
            Jval json = Jval.read(file.readString());
            // Only an explicit boolean true allows outbound requests.
            if (!json.has("enabled")) return null;
            if (!json.get("enabled").isBoolean()) throw new IllegalArgumentException("Invalid enabled flag");
            if (!json.get("enabled").isTrue()) return null;
            String url = json.getString("url").trim().replaceAll("/+$", "");
            if (url.isEmpty()) throw new IllegalArgumentException("Missing DoctorBot URL");
            URI uri = URI.create(url);
            String server = json.getString("server");
            String token = json.getString("token");
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null ||
                    uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null ||
                    !server.matches("[a-z0-9_-]{1,32}") || !token.matches("[A-Za-z0-9_-]{32,128}")) {
                throw new IllegalArgumentException("Invalid DoctorBot configuration");
            }
            return new Config(url, server, token);
        }

        @Override
        public String toString() {
            return "DoctorBot (" + server + ")";
        }
    }

    private final Config config;
    private final DataBaseConnector database;
    private final BanService banService;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ScheduledExecutorService workers = Executors.newScheduledThreadPool(2, task -> {
        Thread thread = new Thread(task, "ServerUnify-DoctorBot");
        thread.setDaemon(true);
        return thread;
    });
    private String result = "{}";
    private boolean pollFailed, logFailed;

    public DoctorBridge(Config config, DataBaseConnector database, BanService banService) {
        this.config = config;
        this.database = database;
        this.banService = banService;
    }

    public void start() {
        workers.scheduleWithFixedDelay(this::poll, 0, 2, TimeUnit.SECONDS);
        workers.scheduleWithFixedDelay(this::sendEvent, 1, 2, TimeUnit.SECONDS);
    }

    private String post(String path, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(config.url() + path))
                .timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + config.token())
                .header("X-Server", config.server())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
        return response.body();
    }

    private void poll() {
        try {
            long start = System.nanoTime();
            Jval command = Jval.read(post("/poll", result));
            result = "{}";
            if (pollFailed) Log.info("[ServerUnify] DoctorBot connection restored");
            pollFailed = false;
            if (!command.has("id")) return;
            CompletableFuture<String> reply = new CompletableFuture<>();
            // Never run a delayed command after a server freeze or a slow network response.
            Core.app.post(() -> {
                if (workers.isShutdown() || reply.isDone() || System.nanoTime() - start > 5_000_000_000L) {
                    reply.complete("Command expired.");
                    return;
                }
                try {
                    String user = command.getString("moderator");
                    if (!user.matches("[0-9]{1,20}")) throw new IllegalArgumentException();
                    var actor = new DataBaseConnector.Actor("discord:" + user, "Discord " + user);
                    reply.complete(banService.execute(actor, command.getString("action"),
                            command.getInt("target", 0), command.getInt("minutes", 0), command.getString("reason")));
                } catch (RuntimeException e) {
                    Log.err("[ServerUnify] DoctorBot command failed", e);
                    reply.complete("Command failed. Check the server log.");
                }
            });
            String message = reply.completeOnTimeout("Command timed out.", 5, TimeUnit.SECONDS).get();
            result = Jval.newObject().put("id", command.getString("id")).put("message", message)
                    .toString(Jval.Jformat.plain);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            if (!pollFailed) Log.warn("[ServerUnify] DoctorBot poll failed: @. Retrying.", error(e));
            pollFailed = true;
        }
    }

    private void sendEvent() {
        try {
            var event = database.nextEvent();
            if (event == null) return;
            String ack = post("/event", event.payload());
            if (!event.id().equals(ack)) throw new IOException("Missing acknowledgement");
            database.acknowledge(event.id());
            logFailed = false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            if (!logFailed) Log.warn("[ServerUnify] DoctorBot log failed: @. Retrying.", error(e));
            logFailed = true;
        }
    }

    private String error(Exception e) {
        return e instanceof IOException ? e.getMessage() : e.getClass().getSimpleName();
    }

    @Override
    public void close() {
        workers.shutdownNow();
    }
}
