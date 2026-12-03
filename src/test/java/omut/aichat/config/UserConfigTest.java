package omut.aichat.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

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
