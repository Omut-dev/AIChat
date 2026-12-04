package omut.aichat.ui;

import omut.aichat.support.StubHttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class OllamaPingTest {

    private StubHttpServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = new StubHttpServer();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.close();
        }
    }

    @Nested
    @DisplayName("ping")
    class Ping {

        @Test
        @DisplayName("Returns connected with model count when endpoint responds 200 with models")
        void connectedWithModels() {
            server.route(200, """
                    {
                      "models": [
                        {"name": "qwen2.5:7b"},
                        {"name": "llama3.1:8b"},
                        {"name": "gemma2:2b"}
                      ]
                    }
                    """);

            String result = ping();

            assertThat(result).isEqualTo("Connected (3 models)");
        }

        @Test
        @DisplayName("Returns connected when endpoint responds 200 without models")
        void connectedWithoutModels() {
            server.route(200, """
                    {"models":[]}
                    """);

            String result = ping();

            assertThat(result).isEqualTo("Connected");
        }

        @Test
        @DisplayName("Returns connected when endpoint responds 200 with an empty body")
        void connectedWithEmptyBody() {
            server.route(200);

            String result = ping();

            assertThat(result).isEqualTo("Connected");
        }

        @Test
        @DisplayName("Returns null when endpoint responds 500")
        void serverError() {
            server.route(500);

            assertThat(ping()).isNull();
        }

        @Test
        @DisplayName("Returns null when endpoint responds 404")
        void notFound() {
            server.route(404);

            assertThat(ping()).isNull();
        }

        @Test
        @DisplayName("Returns null when connection is refused")
        void connectionRefused() {
            int port = server.port();
            server.close();
            server = null;

            assertThat(OllamaPing.ping("http", "127.0.0.1", port, 500))
                    .isNull();
        }

        @Test
        @DisplayName("Returns null when host is invalid")
        void invalidHost() {
            assertThat(OllamaPing.ping("http", "invalid host", 11434, 500))
                    .isNull();
        }

        private String ping() {
            return OllamaPing.ping("http", "127.0.0.1", server.port(), 500);
        }
    }
}
