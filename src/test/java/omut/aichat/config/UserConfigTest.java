package omut.aichat.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;

class UserConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void multipleChangesArePersistedOnceAfterDebounce() throws InterruptedException {
        CountingUserConfig config = new CountingUserConfig(
                tempDir.resolve("config.properties")
        );

        try {
            config.setBaseUrl("http://localhost:11434");
            config.setSelectedModel("llama3");
            config.setTheme("dark");
            config.setTemperature(0.7);

            assertThat(config.firstWrite.await(2, TimeUnit.SECONDS)).isTrue();

            Thread.sleep(600);

            assertThat(config.writeCount.get()).isEqualTo(1);
        } finally {
            config.shutdown();
        }
    }

    @Test
    void flushPersistsChangesImmediately() throws InterruptedException {
        CountingUserConfig config = new CountingUserConfig(
                tempDir.resolve("config.properties")
        );

        try {
            config.setTheme("dark");

            config.flush();

            assertThat(config.writeCount.get()).isEqualTo(1);
            assertThat(Files.exists(tempDir.resolve("config.properties"))).isTrue();

            Thread.sleep(600);

            assertThat(config.writeCount.get()).isEqualTo(1);
        } finally {
            config.shutdown();
        }
    }

    @Test
    void shutdownPersistsPendingChanges() {
        Path configFile = tempDir.resolve("config.properties");

        CountingUserConfig config = new CountingUserConfig(configFile);

        config.setTheme("dark");
        config.setSelectedModel("llama3");

        config.shutdown();

        assertThat(config.writeCount.get()).isEqualTo(1);
        assertThat(Files.exists(configFile)).isTrue();

        UserConfig loadedConfig = new UserConfig(configFile);
        try {
            assertThat(loadedConfig.getTheme()).isEqualTo("dark");
            assertThat(loadedConfig.getSelectedModel()).isEqualTo("llama3");
        } finally {
            loadedConfig.shutdown();
        }
    }

    @Test
    void changesAfterShutdownArePersistedImmediately() {
        Path configFile = tempDir.resolve("config.properties");
        CountingUserConfig config = new CountingUserConfig(configFile);

        config.shutdown();
        int writesAfterShutdown = config.writeCount.get();

        config.setTheme("dark");

        assertThat(config.writeCount.get()).isEqualTo(writesAfterShutdown + 1);

        UserConfig loadedConfig = new UserConfig(configFile);
        try {
            assertThat(loadedConfig.getTheme()).isEqualTo("dark");
        } finally {
            loadedConfig.shutdown();
        }
    }

    @Test
    void shutdownCanBeCalledMultipleTimes() {
        CountingUserConfig config =
                new CountingUserConfig(tempDir.resolve("config.properties"));

        config.setTheme("dark");

        config.shutdown();
        config.shutdown();

        assertThat(config.writeCount.get()).isEqualTo(1);
    }

    @Test
    void flushWithoutChangesDoesNotCreateFile() {
        Path configFile = tempDir.resolve("config.properties");
        UserConfig config = new UserConfig(configFile);

        try {
            config.flush();

            assertThat(Files.exists(configFile)).isFalse();
        } finally {
            config.shutdown();
        }
    }

    @Test
    void invalidNumericValuesAreIgnored() throws IOException {
        Path configFile = tempDir.resolve("config.properties");

        Files.writeString(configFile, """
            ollama.temperature=invalid
            ollama.request.timeout.minutes=invalid
            """);

        UserConfig config = new UserConfig(configFile);

        try {
            assertThat(config.getTemperature()).isNull();
            assertThat(config.getRequestTimeoutMinutes()).isNull();
        } finally {
            config.shutdown();
        }
    }

    @Test
    void load_whenFileIsDirectory_shouldHandleIOException() throws IOException {
        Path dirInsteadOfFile = tempDir.resolve("config.properties");
        Files.createDirectories(dirInsteadOfFile);

        UserConfig config = new UserConfig(dirInsteadOfFile);

        try {
            assertThat(config.getBaseUrl()).isNull();
            assertThat(config.getTheme()).isNull();
        } finally {
            config.shutdown();
        }
    }

    @Test
    void writeToDisk_whenParentIsFile_shouldHandleIOException() throws IOException {
        Path parentFile = tempDir.resolve("parent-file");
        Files.createFile(parentFile);

        Path invalidConfigPath = parentFile.resolve("config.properties");

        UserConfig config = new UserConfig(invalidConfigPath);

        config.setTheme("dark");
        config.flush();

        assertThat(config.getTheme()).isEqualTo("dark");

        config.shutdown();
    }

    @Test
    void writeToDisk_whenAtomicMoveNotSupported_shouldFallbackToRegularMove() {
        try (var mockedFiles = mockStatic(Files.class)) {
            mockedFiles.when(() -> Files.newBufferedWriter(any(Path.class), eq(StandardCharsets.UTF_8)))
                    .thenReturn(mock(java.io.BufferedWriter.class));

            mockedFiles.when(() -> Files.move(
                            any(Path.class), any(Path.class),
                            eq(StandardCopyOption.REPLACE_EXISTING),
                            eq(StandardCopyOption.ATOMIC_MOVE)))
                    .thenThrow(new AtomicMoveNotSupportedException("src", "dst", "reason"));

            Path dummy = Paths.get("dummy");
            mockedFiles.when(() -> Files.move(
                            any(Path.class), any(Path.class),
                            eq(StandardCopyOption.REPLACE_EXISTING)))
                    .thenReturn(dummy);

            mockedFiles.when(() -> Files.exists(any(Path.class))).thenReturn(false);
            mockedFiles.when(() -> Files.createDirectories(any(Path.class))).thenReturn(dummy);

            UserConfig config = new UserConfig(tempDir.resolve("config.properties"));
            config.setTheme("dark");
            config.flush();

            mockedFiles.verify(() -> Files.move(
                    any(Path.class), any(Path.class),
                    eq(StandardCopyOption.REPLACE_EXISTING)), times(1));
        }
    }

    @Test
    void writeToDisk_whenCleanupFails_shouldHandleNestedIOException() {
        try (var mockedFiles = mockStatic(Files.class)) {
            mockedFiles.when(() -> Files.newBufferedWriter(any(Path.class), eq(StandardCharsets.UTF_8)))
                    .thenThrow(new IOException("Disk full"));

            mockedFiles.when(() -> Files.deleteIfExists(any(Path.class)))
                    .thenThrow(new IOException("Cannot delete"));

            UserConfig config = new UserConfig(tempDir.resolve("config.properties"));
            config.setTheme("dark");
            config.flush();

            assertThat(config.getTheme()).isEqualTo("dark");
        }
    }

    @Test
    void splitCsv_whenNull_shouldReturnEmptyList() {
        assertThat(UserConfig.splitCsv(null)).isEmpty();
    }

    @Test
    void splitCsv_whenEmptyOrBlank_shouldReturnEmptyList() {
        assertThat(UserConfig.splitCsv("")).isEmpty();
        assertThat(UserConfig.splitCsv("   ")).isEmpty();
    }

    @Test
    void splitCsv_shouldTrimTokensAndIgnoreEmptyEntries() {
        assertThat(UserConfig.splitCsv(", first, ,second,, third,"))
                .containsExactly("first", "second", "third");
    }

    @Test
    void splitCsv_shouldPreserveDuplicates() {
        assertThat(UserConfig.splitCsv("first,second,first"))
                .containsExactly("first", "second", "first");
    }

    @Test
    void load_whenPropertiesFileIsCorrupted_shouldStartWithEmptySettings() throws IOException {
        Path configFile = tempDir.resolve("config.properties");

        Files.writeString(configFile, """
            ollama.temperature=0.5
            ollama.selected.model=llama3
            broken=\\uZZZZ
            """);

        UserConfig config = new UserConfig(configFile);

        try {
            assertThat(config.getTemperature()).isNull();
            assertThat(config.getSelectedModel()).isNull();
            assertThat(config.getBaseUrl()).isNull();
            assertThat(config.getServerList()).isEmpty();
            assertThat(config.getPromptsList()).isEmpty();
        } finally {
            config.shutdown();
        }
    }

    @Test
    void concurrentUpdates_shouldPersistAllPropertiesWithoutCorruption() throws Exception {
        Path configFile = tempDir.resolve("config.properties");

        int threadCount = 8;
        int updatesPerThread = 50;

        UserConfig config = new UserConfig(configFile);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int thread = 0; thread < threadCount; thread++) {
                int threadId = thread;

                futures.add(executor.submit(() -> {
                    ready.countDown();

                    if (!start.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Timed out waiting for concurrent start"
                        );
                    }

                    for (int i = 0; i < updatesPerThread; i++) {
                        String promptId = "prompt-" + threadId + "-" + i;
                        String value = "text-" + threadId + "-" + i;

                        config.setPromptField(
                                promptId,
                                ConfigKeys.PROMPT_TEXT_SUFFIX,
                                value
                        );
                    }

                    return null;
                }));
            }

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }

            config.flush();

            Properties saved = new Properties();

            try (var reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                saved.load(reader);
            }

            assertThat(saved).hasSize(threadCount * updatesPerThread);

            for (int thread = 0; thread < threadCount; thread++) {
                for (int i = 0; i < updatesPerThread; i++) {
                    String promptId = "prompt-" + thread + "-" + i;
                    String key = ConfigKeys.promptKey(
                            promptId,
                            ConfigKeys.PROMPT_TEXT_SUFFIX
                    );

                    assertThat(saved.getProperty(key))
                            .isEqualTo("text-" + thread + "-" + i);
                }
            }
        } finally {
            start.countDown();
            executor.shutdownNow();
            config.shutdown();
        }
    }

    private static class CountingUserConfig extends UserConfig {

        private final AtomicInteger writeCount = new AtomicInteger();
        private final CountDownLatch firstWrite = new CountDownLatch(1);

        CountingUserConfig(Path file) {
            super(file);
        }

        @Override
        synchronized void writeToDisk() {
            writeCount.incrementAndGet();
            firstWrite.countDown();
            super.writeToDisk();
        }
    }
}