package omut.aichat.ui;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import omut.aichat.chat.AIChatMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class TranscriptJsonTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MarkdownRenderer markdown = new MarkdownRenderer();
    private final TranscriptJson transcript = new TranscriptJson(markdown);

    private JsonNode parse(String json) throws Exception {
        return MAPPER.readTree(json);
    }

    private TranscriptJson countingTranscript(AtomicInteger calls) {
        return new TranscriptJson(markdown, source -> {
            calls.incrementAndGet();
            return markdown.renderToHtml(source);
        });
    }

    @Nested
    @DisplayName("Empty history")
    class Empty {

        @Test
        @DisplayName("Empty list → \"[]\"")
        void emptyList() {
            String json = transcript.toJson(List.of());
            assertThat(json).isEqualTo("[]");
        }

        @Test
        @DisplayName("Result is parseable JSON")
        void parseable() throws Exception {
            JsonNode node = parse(transcript.toJson(List.of()));

            assertThat(node.isArray()).isTrue();
            assertThat(node).isEmpty();
        }
    }

    @Nested
    @DisplayName("Single message")
    class Single {

        @Test
        @DisplayName("USER message carries id, role, html, editable")
        void user() throws Exception {
            AIChatMessage msg = AIChatMessage.user("hello");
            JsonNode node = parse(transcript.toJson(List.of(msg))).get(0);

            assertThat(node.get("id").asText()).isEqualTo(msg.id());
            assertThat(node.get("role").asText()).isEqualTo("USER");
            assertThat(node.get("html").asText()).contains("hello");
            assertThat(node.get("editable").asBoolean()).isTrue();
        }

        @Test
        @DisplayName("ASSISTANT message carries role ASSISTANT")
        void assistant() throws Exception {
            AIChatMessage msg = AIChatMessage.assistant("reply", 0L, "model");
            JsonNode node = parse(transcript.toJson(List.of(msg))).get(0);

            assertThat(node.get("role").asText()).isEqualTo("ASSISTANT");
            assertThat(node.get("editable").asBoolean()).isFalse();
        }

        @Test
        @DisplayName("SYSTEM message carries role SYSTEM")
        void system() throws Exception {
            AIChatMessage msg = AIChatMessage.system("prompt");
            JsonNode node = parse(transcript.toJson(List.of(msg))).get(0);

            assertThat(node.get("role").asText()).isEqualTo("SYSTEM");
            assertThat(node.get("editable").asBoolean()).isFalse();
        }
    }

    @Nested
    @DisplayName("Editable flag")
    class Editable {

        @Test
        @DisplayName("The last USER message is editable")
        void lastUserEditable() throws Exception {
            AIChatMessage u1 = AIChatMessage.user("first");
            AIChatMessage a1 = AIChatMessage.assistant("reply", 0L, "model");
            AIChatMessage u2 = AIChatMessage.user("second");

            JsonNode node = parse(
                    transcript.toJson(List.of(u1, a1, u2)));

            assertThat(node.get(0).get("editable").asBoolean()).isFalse();
            assertThat(node.get(1).get("editable").asBoolean()).isFalse();
            assertThat(node.get(2).get("editable").asBoolean()).isTrue();
        }

        @Test
        @DisplayName("Only the last USER, not an earlier one")
        void earlierUserNotEditable() throws Exception {
            AIChatMessage u1 = AIChatMessage.user("first");
            AIChatMessage u2 = AIChatMessage.user("second");

            JsonNode node = parse(
                    transcript.toJson(List.of(u1, u2)));

            assertThat(node.get(0).get("editable").asBoolean()).isFalse();
            assertThat(node.get(1).get("editable").asBoolean()).isTrue();
        }

        @Test
        @DisplayName("No USER message → nothing editable")
        void noUser() throws Exception {
            AIChatMessage a1 = AIChatMessage.assistant("reply", 0L, "model");

            JsonNode node = parse(
                    transcript.toJson(List.of(a1)));

            assertThat(node.get(0).get("editable").asBoolean()).isFalse();
        }
    }

    @Nested
    @DisplayName("HTML rendering")
    class HtmlRendering {

        @Test
        @DisplayName("Markdown is rendered to HTML")
        void markdownBecomesHtml() throws Exception {
            AIChatMessage msg = AIChatMessage.user("**bold**");
            JsonNode node = parse(transcript.toJson(List.of(msg))).get(0);

            assertThat(node.get("html").asText()).contains("<strong>bold</strong>");
        }

        @Test
        @DisplayName("Script tags in source are not present as raw HTML")
        void scriptSanitized() throws Exception {
            AIChatMessage msg = AIChatMessage.user("<script>alert(1)</script>");
            JsonNode node = parse(transcript.toJson(List.of(msg))).get(0);

            assertThat(node.get("html").asText()).doesNotContain("<script>");
        }

        @Test
        @DisplayName("Newlines inside html are preserved in the JSON string")
        void newlinesInsideHtml() throws Exception {
            AIChatMessage msg = AIChatMessage.user("line one\nline two");
            JsonNode node = parse(transcript.toJson(List.of(msg))).get(0);

            assertThat(node.get("html").asText()).contains("\n");
        }
    }

    @Nested
    @DisplayName("Multiple messages")
    class Multiple {

        @Test
        @DisplayName("Order is preserved")
        void order() throws Exception {
            AIChatMessage u1 = AIChatMessage.user("one");
            AIChatMessage a1 = AIChatMessage.assistant("two", 0L, "m");
            AIChatMessage u2 = AIChatMessage.user("three");

            JsonNode node = parse(
                    transcript.toJson(List.of(u1, a1, u2)));

            assertThat(node).hasSize(3);
            assertThat(node.get(0).get("id").asText()).isEqualTo(u1.id());
            assertThat(node.get(1).get("id").asText()).isEqualTo(a1.id());
            assertThat(node.get(2).get("id").asText()).isEqualTo(u2.id());
        }

        @Test
        @DisplayName("Each message has its own unique id")
        void uniqueIds() throws Exception {
            AIChatMessage u1 = AIChatMessage.user("a");
            AIChatMessage u2 = AIChatMessage.user("b");

            JsonNode node = parse(
                    transcript.toJson(List.of(u1, u2)));

            assertThat(node.get(0).get("id").asText())
                    .isNotEqualTo(node.get(1).get("id").asText());
        }
    }

    @Nested
    @DisplayName("HTML cache")
    class HtmlCache {

        @Test
        @DisplayName("Repeated serialization does not re-render unchanged messages")
        void cacheHit() {
            AtomicInteger calls = new AtomicInteger();
            TranscriptJson cachedTranscript = countingTranscript(calls);

            AIChatMessage msg = AIChatMessage.user("hello");

            String first = cachedTranscript.toJson(List.of(msg));
            String second = cachedTranscript.toJson(List.of(msg));

            assertThat(calls.get()).isEqualTo(1);
            assertThat(second).isEqualTo(first);
        }

        @Test
        @DisplayName("New message renders only its own HTML")
        void newMessage() {
            AtomicInteger calls = new AtomicInteger();
            TranscriptJson cachedTranscript = countingTranscript(calls);

            AIChatMessage first = AIChatMessage.user("first");
            AIChatMessage second = AIChatMessage.assistant("second", 0L, "model");

            cachedTranscript.toJson(List.of(first));
            cachedTranscript.toJson(List.of(first, second));

            assertThat(calls.get()).isEqualTo(2);
        }

        @Test
        @DisplayName("Editing a message invalidates its cached HTML")
        void editedMessage() throws Exception {
            AtomicInteger calls = new AtomicInteger();
            TranscriptJson cachedTranscript = countingTranscript(calls);

            AIChatMessage original = AIChatMessage.user("original");

            AIChatMessage edited = new AIChatMessage(
                    original.id(),
                    original.role(),
                    "edited",
                    original.durationMillis(),
                    original.timestamp(),
                    original.model()
            );

            cachedTranscript.toJson(List.of(original));
            JsonNode node = parse(cachedTranscript.toJson(List.of(edited)));

            assertThat(calls.get()).isEqualTo(2);
            assertThat(node.get(0).get("html").asText()).contains("edited");
            assertThat(node.get(0).get("html").asText()).doesNotContain("original");
        }

        @Test
        @DisplayName("Deleting a message removes its cached HTML")
        void deletedMessage() {
            AtomicInteger calls = new AtomicInteger();
            TranscriptJson cachedTranscript = countingTranscript(calls);

            AIChatMessage first = AIChatMessage.user("first");
            AIChatMessage second = AIChatMessage.assistant("second", 0L, "model");

            cachedTranscript.toJson(List.of(first, second));

            cachedTranscript.toJson(List.of(second));
            cachedTranscript.toJson(List.of(second));

            assertThat(calls.get()).isEqualTo(2);
        }

        @Test
        @DisplayName("Re-adding a deleted message renders its HTML again")
        void readdedMessage() {
            AtomicInteger calls = new AtomicInteger();
            TranscriptJson cachedTranscript = countingTranscript(calls);

            AIChatMessage msg = AIChatMessage.user("hello");

            cachedTranscript.toJson(List.of(msg));
            cachedTranscript.toJson(List.of());
            cachedTranscript.toJson(List.of(msg));

            assertThat(calls.get()).isEqualTo(2);
        }

        @Test
        @DisplayName("Clearing history removes all cached entries")
        void clearedHistory() {
            AtomicInteger calls = new AtomicInteger();
            TranscriptJson cachedTranscript = countingTranscript(calls);

            AIChatMessage first = AIChatMessage.user("first");
            AIChatMessage second = AIChatMessage.assistant("second", 0L, "model");

            cachedTranscript.toJson(List.of(first, second));
            cachedTranscript.toJson(List.of());

            cachedTranscript.toJson(List.of(first, second));

            assertThat(calls.get()).isEqualTo(4);
        }
    }
}
