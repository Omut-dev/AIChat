package omut.aichat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * HTTP client for Ollama server lifecycle operations.
 *
 * <p>Provides availability checks, model listing and connection testing.
 * Streaming requests are handled separately by {@link OllamaLlmService}.</p>
 */
public class OllamaHttpClient {

    private static final Logger log = LoggerFactory.getLogger(OllamaHttpClient.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final int AVAILABILITY_TIMEOUT_MS = 1500;
    private static final int LIST_MODELS_TIMEOUT_MS = 2000;
    private static final int DEFAULT_PING_TIMEOUT_MS = 2000;

    /**
     * Checks whether the specified Ollama server is available.
     *
     * @param baseUrl server base URL
     * @return {@code true} if the server responds with HTTP 200
     */
    public boolean isAvailable(String baseUrl) {
        HttpURLConnection connection = null;

        try {
            connection = openTagsConnection(baseUrl, AVAILABILITY_TIMEOUT_MS);
            return connection.getResponseCode() == HttpURLConnection.HTTP_OK;
        } catch (Exception e) {
            return false;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * Retrieves the names of models available on the specified Ollama server.
     *
     * @param baseUrl server base URL
     * @return model names, or an empty list if the request fails
     */
    public List<String> listModels(String baseUrl) {
        List<String> result = new ArrayList<>();
        HttpURLConnection connection = null;

        try {
            connection = openTagsConnection(baseUrl, LIST_MODELS_TIMEOUT_MS);

            JsonNode root = MAPPER.readTree(connection.getInputStream());
            JsonNode models = root.get("models");

            if (models != null && models.isArray()) {
                for (JsonNode node : models) {
                    JsonNode name = node.get("name");
                    if (name != null) {
                        result.add(name.asText());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to list models from {}: {}", baseUrl, e.getMessage());
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }

        return result;
    }

    /**
     * Tests connectivity to an Ollama server.
     *
     * @param protocol server protocol
     * @param host     server hostname or IP address
     * @param port     server port
     * @return connection status message, or {@code null} if the connection fails
     */
    public String ping(String protocol, String host, int port) {
        return ping(protocol, host, port, DEFAULT_PING_TIMEOUT_MS);
    }

    /**
     * Tests connectivity to an Ollama server using a custom timeout.
     *
     * @param protocol      server protocol
     * @param host          server hostname or IP address
     * @param port          server port
     * @param timeoutMillis connection and read timeout in milliseconds
     * @return connection status message, or {@code null} if the connection fails
     */
    public String ping(String protocol, String host, int port, int timeoutMillis) {
        if (protocol == null || protocol.isBlank()) {
            protocol = "http";
        }

        if (host == null || host.isBlank()) {
            return null;
        }

        if (port <= 0 || port > 65535 || timeoutMillis <= 0) {
            return null;
        }

        String baseUrl = protocol + "://" + host + ":" + port;
        HttpURLConnection connection = null;

        try {
            connection = openTagsConnection(baseUrl, timeoutMillis);

            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return null;
            }

            byte[] body = connection.getInputStream().readAllBytes();
            String text = new String(body, StandardCharsets.UTF_8);

            int count = countOccurrences(text);

            return count == 0
                    ? "Connected"
                    : "Connected (" + count + " models)";
        } catch (IOException | IllegalArgumentException e) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private HttpURLConnection openTagsConnection(String baseUrl, int timeoutMillis)
            throws IOException {

        HttpURLConnection connection = (HttpURLConnection)
                URI.create(baseUrl + "/api/tags").toURL().openConnection();

        connection.setRequestMethod("GET");
        connection.setConnectTimeout(timeoutMillis);
        connection.setReadTimeout(timeoutMillis);

        return connection;
    }

    private static int countOccurrences(String haystack) {
        int count = 0;
        int index = 0;

        while ((index = haystack.indexOf("\"name\"", index)) != -1) {
            count++;
            index += "\"name\"".length();
        }

        return count;
    }
}