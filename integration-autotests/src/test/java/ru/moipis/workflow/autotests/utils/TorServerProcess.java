package ru.moipis.workflow.autotests.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Запускает веб-приложение лабораторной 3-2 как отдельный процесс ОС
 * ({@code mvn -Pweb-3-2 compile exec:java} — та же команда, что в README) и общается с ним только по HTTP.
 * Журнал читается с диска по пути, который приложение печатает при старте. Импортов классов продакшена нет.
 */
public final class TorServerProcess implements AutoCloseable {
    private static final Pattern READY_LINE = Pattern.compile("Task 3-2: http://127\\.0\\.0\\.1:(\\d+)/tor\\.html");
    private static final String JOURNAL_PREFIX = "Journal: ";
    private static final Duration READY_TIMEOUT = Duration.ofSeconds(180);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Process process;
    private final int port;
    private final Path journalPath;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private TorServerProcess(Process process, int port, Path journalPath) {
        this.process = process;
        this.port = port;
        this.journalPath = journalPath;
    }

    /**
     * Поднимает сервер на свободном порту и ждёт строки готовности вместе с путём журнала.
     */
    public static TorServerProcess start() throws IOException {
        ProcessBuilder builder = new ProcessBuilder(
                "mvn", "-q", "-Pweb-3-2", "compile", "exec:java", "-Dexec.args=--port 0");
        builder.directory(WorkflowServerProcess.lab1Directory().toFile());
        builder.redirectErrorStream(true);
        Process process = builder.start();
        BlockingQueue<String> lines = pump(process);

        Integer port = null;
        List<String> startup = new ArrayList<>();
        long deadline = System.nanoTime() + READY_TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            String line = poll(lines);
            if (line == null) {
                if (!process.isAlive()) break;
                continue;
            }
            Matcher ready = READY_LINE.matcher(line);
            if (ready.find()) {
                port = Integer.parseInt(ready.group(1));
                continue;
            }
            if (line.startsWith(JOURNAL_PREFIX) && port != null) {
                return new TorServerProcess(process, port, Path.of(line.substring(JOURNAL_PREFIX.length()).strip()));
            }
            startup.add(line);
        }
        process.destroyForcibly();
        throw new IllegalStateException("Task 3-2 server did not become ready within " + READY_TIMEOUT
                + ". Output: " + startup);
    }

    private static BlockingQueue<String> pump(Process process) {
        BlockingQueue<String> lines = new LinkedBlockingQueue<>();
        Thread pump = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) lines.add(line);
            } catch (IOException ignored) {
                // Процесс завершился; больше нечего читать.
            }
        }, "tor-server-stdout");
        pump.setDaemon(true);
        pump.start();
        return lines;
    }

    private static String poll(BlockingQueue<String> lines) {
        try {
            return lines.poll(200, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new UncheckedIOException(new IOException("Interrupted while waiting for the server output"));
        }
    }

    /**
     * Отправляет HTTP-запрос запущенному серверу.
     */
    public HttpResponse<String> send(String method, String path, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    /**
     * Разбирает тело ответа как JSON.
     */
    public JsonNode json(HttpResponse<String> response) throws IOException {
        return MAPPER.readTree(response.body());
    }

    /**
     * Читает JSONL-журнал с диска в порядке записи. Пустой файл и ещё не созданный файл дают пустой список.
     */
    public List<JsonNode> journal() throws IOException {
        if (Files.notExists(journalPath)) return List.of();
        List<JsonNode> entries = new ArrayList<>();
        for (String line : Files.readAllLines(journalPath, StandardCharsets.UTF_8)) {
            if (!line.isBlank()) entries.add(MAPPER.readTree(line));
        }
        return entries;
    }

    public Path journalPath() {
        return journalPath;
    }

    @Override
    public void close() {
        http.close();
        if (process.isAlive()) {
            process.destroy();
            try {
                if (!process.waitFor(20, TimeUnit.SECONDS)) process.destroyForcibly();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
            }
        }
    }
}
