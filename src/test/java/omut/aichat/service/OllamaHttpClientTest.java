package omut.aichat.service;

import omut.aichat.support.StubHttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OllamaHttpClient")
class OllamaHttpClientTest {

    private StubHttpServer server;
    private OllamaHttpClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = new StubHttpServer();
        client = new OllamaHttpClient();
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    @Nested
    @DisplayName("isAvailable")
    class IsAvailable {

        @Test
        @DisplayName("Returns true when server responds with 200")
        void returnsTrueWhenServerRespondsWith200() {
            server.route(200, "{}");

            assertThat(client.isAvailable(server.baseUrl())).isTrue();
        }

        @Test
        @DisplayName("Returns false when server responds with 500")
        void returnsFalseWhenServerRespondsWith500() {
            server.route(500, "{}");

            assertThat(client.isAvailable(server.baseUrl())).isFalse();
        }

        @Test
        @DisplayName("Returns false when server responds with 404")
        void returnsFalseWhenServerRespondsWith404() {
            server.route(404, "{}");

            assertThat(client.isAvailable(server.baseUrl())).isFalse();
        }
    }

    @Nested
    @DisplayName("listModels")
    class ListModels {

        @Test
        @DisplayName("Returns model names from server response")
        void returnsModelNames() {
            server.route(200, """
                    {
                      "models": [
                        {"name": "llama3.2:latest"},
                        {"name": "qwen2.5:latest"},
                        {"name": "mistral:latest"}
                      ]
                    }
                    """);

            assertThat(client.listModels(server.baseUrl()))
                    .containsExactly(
                            "llama3.2:latest",
                            "qwen2.5:latest",
                            "mistral:latest"
                    );
        }

        @Test
        @DisplayName("Returns empty list when no models are available")
        void returnsEmptyListWhenNoModelsAvailable() {
            server.route(200, """
                    {
                      "models": []
                    }
                    """);

            assertThat(client.listModels(server.baseUrl())).isEmpty();
        }

        @Test
        @DisplayName("Returns empty list when models field is missing")
        void returnsEmptyListWhenModelsFieldIsMissing() {
            server.route(200, "{}");

            assertThat(client.listModels(server.baseUrl())).isEmpty();
        }

        @Test
        @DisplayName("Returns empty list when server responds with an error")
        void returnsEmptyListWhenServerRespondsWithError() {
            server.route(500, "{}");

            assertThat(client.listModels(server.baseUrl())).isEmpty();
        }

        @Test
        @DisplayName("Returns empty list when response contains malformed JSON")
        void returnsEmptyListWhenResponseContainsMalformedJson() {
            server.route(200, "not-json");

            assertThat(client.listModels(server.baseUrl())).isEmpty();
        }
    }

    @Nested
    @DisplayName("ping")
    class Ping {

        @Test
        @DisplayName("Returns connected message with model count")
        void returnsConnectedMessageWithModelCount() {
            server.route(200, """
                    {
                      "models": [
                        {"name": "llama3.2:latest"},
                        {"name": "qwen2.5:latest"},
                        {"name": "mistral:latest"}
                      ]
                    }
                    """);

            assertThat(client.ping("http", "127.0.0.1", server.port(), 500))
                    .isEqualTo("Connected (3 models)");
        }

        @Test
        @DisplayName("Returns connected message when no models are available")
        void returnsConnectedMessageWhenNoModelsAvailable() {
            server.route(200, """
                    {
                      "models": []
                    }
                    """);

            assertThat(client.ping("http", "127.0.0.1", server.port(), 500))
                    .isEqualTo("Connected");
        }

        @Test
        @DisplayName("Returns connected message when response body is empty")
        void returnsConnectedMessageWhenResponseBodyIsEmpty() {
            server.route(200, "");

            assertThat(client.ping("http", "127.0.0.1", server.port(), 500))
                    .isEqualTo("Connected");
        }

        @Test
        @DisplayName("Returns null when server responds with 500")
        void returnsNullWhenServerRespondsWith500() {
            server.route(500, "{}");

            assertThat(client.ping("http", "127.0.0.1", server.port(), 500))
                    .isNull();
        }

        @Test
        @DisplayName("Returns null when server responds with 404")
        void returnsNullWhenServerRespondsWith404() {
            server.route(404, "{}");

            assertThat(client.ping("http", "127.0.0.1", server.port(), 500))
                    .isNull();
        }

        @Test
        @DisplayName("Returns null when host is blank")
        void returnsNullWhenHostIsBlank() {
            assertThat(client.ping("http", " ", server.port(), 500))
                    .isNull();
        }

        @Test
        @DisplayName("Returns null when host is invalid")
        void returnsNullWhenHostIsInvalid() {
            assertThat(client.ping("http", "invalid host", server.port(), 500))
                    .isNull();
        }

        @Test
        @DisplayName("Returns null when port is invalid")
        void returnsNullWhenPortIsInvalid() {
            assertThat(client.ping("http", "127.0.0.1", 0, 500))
                    .isNull();

            assertThat(client.ping("http", "127.0.0.1", 65536, 500))
                    .isNull();
        }

        @Test
        @DisplayName("Returns null when timeout is invalid")
        void returnsNullWhenTimeoutIsInvalid() {
            assertThat(client.ping("http", "127.0.0.1", server.port(), 0))
                    .isNull();
        }

        @Test
        @DisplayName("Returns null when connection is refused")
        void returnsNullWhenConnectionIsRefused() throws Exception {
            int unusedPort;

            try (ServerSocket socket = new ServerSocket(0)) {
                unusedPort = socket.getLocalPort();
            }

            assertThat(client.ping("http", "127.0.0.1", unusedPort, 500))
                    .isNull();
        }

        @Test
        @DisplayName("Uses HTTP when protocol is blank")
        void usesHttpWhenProtocolIsBlank() {
            server.route(200, "{}");

            assertThat(client.ping("", "127.0.0.1", server.port(), 500))
                    .isEqualTo("Connected");
        }

        @Test
        @DisplayName("Uses default timeout when timeout is not specified")
        void usesDefaultTimeoutWhenTimeoutIsNotSpecified() {
            server.route(200, "{}");

            assertThat(client.ping("http", "127.0.0.1", server.port()))
                    .isEqualTo("Connected");
        }
    }
}
