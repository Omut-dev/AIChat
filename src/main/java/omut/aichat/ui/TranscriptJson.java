package omut.aichat.ui;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import omut.aichat.chat.AIChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Serializes the chat history into a JSON payload for {@code chat.js}.
 * <p>
 * The DOM shape of a transcript row lives in JavaScript. Java only
 * hands over data: message id, role, rendered HTML, and whether the
 * row should offer the Edit action. {@code chat.js} decides which
 * element wraps them, which {@code data-*} attributes to set, and how
 * to decorate the result.
 */
public final class TranscriptJson {

    private static final Logger log = LoggerFactory.getLogger(TranscriptJson.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Map<String, String> htmlCache = new HashMap<>();
    private final Map<String, String> markdownCache = new HashMap<>();

    private final MarkdownRenderer markdown;
    private final Function<String, String> htmlRenderer;

    public TranscriptJson(MarkdownRenderer markdown) {
        this(markdown, markdown::renderToHtml);
    }

    public TranscriptJson(
            MarkdownRenderer markdown,
            Function<String, String> htmlRenderer
    ) {
        this.markdown = Objects.requireNonNull(markdown);
        this.htmlRenderer = Objects.requireNonNull(htmlRenderer);
    }

    /**
     * Serializes the history into a JSON array. Each element is:
     * {@code { "id": "...", "role": "USER|ASSISTANT|SYSTEM",
     *           "html": "<p>...</p>", "editable": true|false }}.
     * <p>
     * {@code editable} is {@code true} only for the last USER message.
     * When the history contains no USER messages, {@code editable}
     * is {@code false} for every row.
     * <p>
     * HTML is cached by message ID. Cached entries are invalidated
     * when the formatted Markdown changes or the message is removed
     * from the history.
     * <p>
     * On serialization failure (should not happen — we only put
     * strings and booleans in) returns an empty array so the UI
     * clears rather than crashes.
     */
    public synchronized String toJson(List<AIChatMessage> history) {
        String lastUserId = lastUserId(history);
        ArrayNode array = MAPPER.createArrayNode();

        Set<String> currentIds = new HashSet<>();
        for (AIChatMessage message : history) {
            currentIds.add(message.id());
        }

        htmlCache.keySet().retainAll(currentIds);
        markdownCache.keySet().retainAll(currentIds);

        for (AIChatMessage message : history) {
            ObjectNode node = array.addObject();
            node.put("id", message.id());
            node.put("role", message.role().name());

            String formattedMarkdown = markdown.formatMessage(message);
            String html = getHtml(message.id(), formattedMarkdown);

            node.put("html", html);
            // Explicit contract: editable only for the last USER message.
            // Objects.equals is null-safe when there are no USER messages.
            node.put("editable", Objects.equals(message.id(), lastUserId));
        }

        try {
            return MAPPER.writeValueAsString(array);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialise transcript: {}", e.getMessage());
            return "[]";
        }
    }

    private String getHtml(String messageId, String formattedMarkdown) {
        String cachedMarkdown = markdownCache.get(messageId);
        String cachedHtml = htmlCache.get(messageId);

        if (cachedHtml != null && formattedMarkdown.equals(cachedMarkdown)) {
            return cachedHtml;
        }

        String html = htmlRenderer.apply(formattedMarkdown);
        markdownCache.put(messageId, formattedMarkdown);
        htmlCache.put(messageId, html);

        return html;
    }

    private static String lastUserId(List<AIChatMessage> history) {
        for (int i = history.size() - 1; i >= 0; i--) {
            if (history.get(i).role() == AIChatMessage.Role.USER) {
                return history.get(i).id();
            }
        }
        return null;
    }
}
