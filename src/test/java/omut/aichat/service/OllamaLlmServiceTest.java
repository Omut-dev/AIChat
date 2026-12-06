package omut.aichat.service;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import omut.aichat.chat.AIChatMessage;
import omut.aichat.chat.LlmResponse;
import omut.aichat.chat.StreamingCallback;
import omut.aichat.config.AppConfig;
import omut.aichat.support.StubHttpServer;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class OllamaLlmServiceTest {

    private StubHttpServer server;
    private AppConfig config;
    private OllamaHttpClient httpClient;

    @BeforeEach
    void setUp() throws IOException {
        server = new StubHttpServer();

        config = mock(AppConfig.class);
        when(config.getBaseUrl()).thenReturn(server.baseUrl());
        when(config.requestTimeoutMinutes()).thenReturn(5);
        when(config.temperature()).thenReturn(0.5);

        httpClient = mock(OllamaHttpClient.class);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.close();
        }
    }

    @Nested
    @DisplayName("HTTP client delegation")
    class HttpClientDelegation {

        @Test
        @DisplayName("Delegates isAvailable to HTTP client")
        void delegatesIsAvailable() {
            when(httpClient.isAvailable(server.baseUrl())).thenReturn(true);

            OllamaLlmService service = new OllamaLlmService(
                    config,
                    "qwen2.5:7b",
                    _ -> mock(StreamingChatModel.class),
                    httpClient
            );

            assertThat(service.isAvailable()).isTrue();

            verify(httpClient).isAvailable(server.baseUrl());
        }

        @Test
        @DisplayName("Returns false when HTTP client reports server unavailable")
        void returnsFalseWhenServerUnavailable() {
            when(httpClient.isAvailable(server.baseUrl())).thenReturn(false);

            OllamaLlmService service = new OllamaLlmService(
                    config,
                    "qwen2.5:7b",
                    _ -> mock(StreamingChatModel.class),
                    httpClient
            );

            assertThat(service.isAvailable()).isFalse();

            verify(httpClient).isAvailable(server.baseUrl());
        }

        @Test
        @DisplayName("Delegates listModels to HTTP client")
        void delegatesListModels() {
            List<String> models = List.of(
                    "qwen2.5:7b",
                    "llama3.1:8b",
                    "gemma2:2b"
            );

            when(httpClient.listModels(server.baseUrl())).thenReturn(models);

            OllamaLlmService service = new OllamaLlmService(
                    config,
                    "qwen2.5:7b",
                    _ -> mock(StreamingChatModel.class),
                    httpClient
            );

            assertThat(service.listModels())
                    .containsExactly("qwen2.5:7b", "llama3.1:8b", "gemma2:2b");

            verify(httpClient).listModels(server.baseUrl());
        }

        @Test
        @DisplayName("Returns empty list when HTTP client returns no models")
        void returnsEmptyListWhenNoModelsAvailable() {
            when(httpClient.listModels(server.baseUrl())).thenReturn(List.of());

            OllamaLlmService service = new OllamaLlmService(
                    config,
                    "qwen2.5:7b",
                    _ -> mock(StreamingChatModel.class),
                    httpClient
            );

            assertThat(service.listModels()).isEmpty();

            verify(httpClient).listModels(server.baseUrl());
        }
    }

    @Nested
    @DisplayName("switchModel")
    class SwitchModel {

        @Test
        @DisplayName("Sets current model and returns it")
        void valid() {
            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b");

            service.switchModel("llama3.1:8b");

            assertThat(service.currentModel()).isEqualTo("llama3.1:8b");
        }

        @Test
        @DisplayName("Throws on null model name")
        void nullRejected() {
            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b");

            assertThatThrownBy(() -> service.switchModel(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("blank");
        }

        @Test
        @DisplayName("Throws on blank model name")
        void blankRejected() {
            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b");

            assertThatThrownBy(() -> service.switchModel("   "))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("blank");
        }
    }

    @Nested
    @DisplayName("rebuildModel")
    class RebuildModel {

        @Test
        @DisplayName("Keeps the current model after rebuild")
        void keepsModel() {
            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b");

            service.rebuildModel();

            assertThat(service.currentModel()).isEqualTo("qwen2.5:7b");
        }

        @Test
        @DisplayName("Uses the latest config values on rebuild")
        void usesLatestConfig() {
            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b");

            when(config.temperature()).thenReturn(1.5);
            when(config.requestTimeoutMinutes()).thenReturn(30);

            service.rebuildModel();

            assertThat(service.currentModel()).isEqualTo("qwen2.5:7b");

            verify(config, atLeast(2)).temperature();
            verify(config, atLeast(2)).requestTimeoutMinutes();
        }
    }

    @Nested
    @DisplayName("askStreaming")
    class AskStreaming {

        private OllamaLlmService serviceWithStream(String... chunks) {
            StreamingChatModel model = mock(StreamingChatModel.class);

            doAnswer(inv -> {
                StreamingChatResponseHandler handler = inv.getArgument(1);
                for (String chunk : chunks) {
                    handler.onPartialResponse(chunk);
                }
                ChatResponse response = ChatResponse.builder()
                        .aiMessage(AiMessage.from(String.join("", chunks)))
                        .build();
                handler.onCompleteResponse(response);
                return null;
            }).when(model).chat(anyList(), any());

            return new OllamaLlmService(config, "qwen2.5:7b", _ -> model);
        }

        private OllamaLlmService serviceWithError(Throwable error) {
            StreamingChatModel model = mock(StreamingChatModel.class);

            doAnswer(inv -> {
                StreamingChatResponseHandler handler = inv.getArgument(1);
                handler.onError(error);
                return null;
            }).when(model).chat(anyList(), any());

            return new OllamaLlmService(config, "qwen2.5:7b", _ -> model);
        }

        @Test
        @DisplayName("Accumulates chunks and delivers onComplete with text")
        void happyPath() {
            OllamaLlmService service = serviceWithStream("Hello", " ", "world");

            List<AIChatMessage> history = List.of(AIChatMessage.user("hi"));
            AtomicReference<LlmResponse> result = new AtomicReference<>();
            CountDownLatch latch = new CountDownLatch(1);

            service.askStreaming(history, new StreamingCallback() {
                @Override
                public void onToken(String chunk, String fullText) {
                }

                @Override
                public void onComplete(LlmResponse response) {
                    result.set(response);
                    latch.countDown();
                }

                @Override
                public void onError(Throwable error) {
                    latch.countDown();
                }
            });

            assertThat(await(latch)).isTrue();
            assertThat(result.get()).isNotNull();
            assertThat(result.get().text()).isEqualTo("Hello world");
        }

        @Test
        @DisplayName("Emits onToken for every chunk with growing fullText")
        void tokenAccumulation() {
            OllamaLlmService service = serviceWithStream("A", "B", "C");

            List<AIChatMessage> history = List.of(AIChatMessage.user("hi"));
            List<String> chunks = new CopyOnWriteArrayList<>();
            List<String> fullTexts = new CopyOnWriteArrayList<>();
            CountDownLatch latch = new CountDownLatch(1);

            service.askStreaming(history, new StreamingCallback() {
                @Override
                public void onToken(String chunk, String fullText) {
                    chunks.add(chunk);
                    fullTexts.add(fullText);
                }

                @Override
                public void onComplete(LlmResponse response) {
                    latch.countDown();
                }

                @Override
                public void onError(Throwable error) {
                    latch.countDown();
                }
            });

            assertThat(await(latch)).isTrue();
            assertThat(chunks).containsExactly("A", "B", "C");
            assertThat(fullTexts).containsExactly("A", "AB", "ABC");
        }

        @Test
        @DisplayName("Propagates onError from the model")
        void error() {
            OllamaLlmService service = serviceWithError(new RuntimeException("boom"));

            List<AIChatMessage> history = List.of(AIChatMessage.user("hi"));
            AtomicReference<Throwable> captured = new AtomicReference<>();
            CountDownLatch latch = new CountDownLatch(1);

            service.askStreaming(history, new StreamingCallback() {
                @Override
                public void onToken(String chunk, String fullText) {
                }

                @Override
                public void onComplete(LlmResponse response) {
                    latch.countDown();
                }

                @Override
                public void onError(Throwable error) {
                    captured.set(error);
                    latch.countDown();
                }
            });

            assertThat(await(latch)).isTrue();
            assertThat(captured.get()).isNotNull();
            assertThat(captured.get()).hasMessage("boom");
        }

        @Test
        @DisplayName("Rejects a second concurrent request")
        void rejectsSecondRequest() throws Exception {
            StreamingChatModel hangingModel = mock(StreamingChatModel.class);

            CountDownLatch unblock = new CountDownLatch(1);
            CountDownLatch modelEntered = new CountDownLatch(1);

            doAnswer(inv -> {
                modelEntered.countDown();
                if (!unblock.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Тест не разблокировал мок вовремя");
                }
                StreamingChatResponseHandler handler = inv.getArgument(1);
                handler.onError(new RuntimeException("Cancelled"));
                return null;
            }).when(hangingModel).chat(anyList(), any());

            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b", _ -> hangingModel);

            Thread firstRequest = createFirstRequest(service);

            assertThat(modelEntered.await(5, TimeUnit.SECONDS)).isTrue();

            AtomicReference<Throwable> error = new AtomicReference<>();
            CountDownLatch latch = new CountDownLatch(1);
            service.askStreaming(List.of(AIChatMessage.user("hi")), new StreamingCallback() {
                @Override
                public void onToken(String chunk, String fullText) {
                }

                @Override
                public void onComplete(LlmResponse response) {
                }

                @Override
                public void onError(Throwable e) {
                    error.set(e);
                    latch.countDown();
                }
            });

            assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(error.get()).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Another streaming request is already active");

            service.cancelCurrentRequest();
            unblock.countDown();
            firstRequest.join(5000);
        }

        private static @NonNull Thread createFirstRequest(OllamaLlmService service) {
            Thread firstRequest = new Thread(() -> service.askStreaming(
                    List.of(AIChatMessage.user("hi")),
                    new StreamingCallback() {
                        @Override
                        public void onToken(String chunk, String fullText) {
                        }

                        @Override
                        public void onComplete(LlmResponse response) {
                        }

                        @Override
                        public void onError(Throwable error) {
                        }
                    }));
            firstRequest.start();
            return firstRequest;
        }

        @Test
        @DisplayName("Cancellation before handle is set does not throw")
        void cancelBeforeHandle() throws Exception {
            StreamingChatModel model = mock(StreamingChatModel.class);
            CountDownLatch entered = new CountDownLatch(1);

            doAnswer(_ -> {
                entered.countDown();
                return null;
            }).when(model).chat(anyList(), any());

            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b", _ -> model);

            Thread requestThread = createFirstRequest(service);

            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();

            service.cancelCurrentRequest();

            requestThread.interrupt();
        }

        @Test
        @DisplayName("Does not deliver tokens after cancellation")
        void doesNotDeliverTokensAfterCancellation() throws Exception {
            StreamingChatModel model = mock(StreamingChatModel.class);
            AtomicReference<StreamingChatResponseHandler> handlerRef = new AtomicReference<>();
            CountDownLatch modelEntered = new CountDownLatch(1);
            CountDownLatch releaseRequest = new CountDownLatch(1);

            doAnswer(inv -> {
                handlerRef.set(inv.getArgument(1));
                modelEntered.countDown();
                assertThat(releaseRequest.await(5, TimeUnit.SECONDS)).isTrue();
                return null;
            }).when(model).chat(anyList(), any());

            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b", _ -> model);
            List<String> receivedTokens = new CopyOnWriteArrayList<>();

            Thread requestThread = createRequestThread(service, receivedTokens);

            assertThat(modelEntered.await(5, TimeUnit.SECONDS)).isTrue();

            service.cancelCurrentRequest();
            releaseRequest.countDown();

            StreamingChatResponseHandler handler = handlerRef.get();
            assertThat(handler).isNotNull();

            handler.onPartialResponse("late token");
            handler.onError(new RuntimeException("cancelled"));

            requestThread.join(5000);

            assertThat(requestThread.isAlive()).isFalse();
            assertThat(receivedTokens).isEmpty();
        }

        @Test
        @DisplayName("Converts ASSISTANT and SYSTEM messages correctly")
        void convertsAllRoles() {
            StreamingChatModel model = mock(StreamingChatModel.class);
            doAnswer(inv -> {
                StreamingChatResponseHandler handler = inv.getArgument(1);
                handler.onCompleteResponse(ChatResponse.builder()
                        .aiMessage(AiMessage.from("ok"))
                        .build());
                return null;
            }).when(model).chat(anyList(), any());

            OllamaLlmService service = new OllamaLlmService(config, "qwen2.5:7b", _ -> model);

            List<AIChatMessage> history = List.of(
                    AIChatMessage.system("You are helpful"),
                    AIChatMessage.user("hi"),
                    AIChatMessage.assistant("hello", 100, "model")
            );

            CountDownLatch latch = new CountDownLatch(1);
            service.askStreaming(history, new StreamingCallback() {
                @Override
                public void onToken(String chunk, String fullText) {
                }

                @Override
                public void onComplete(LlmResponse response) {
                    latch.countDown();
                }

                @Override
                public void onError(Throwable error) {
                    latch.countDown();
                }
            });

            assertThat(await(latch)).isTrue();
        }

        private static @NonNull Thread createRequestThread(
                OllamaLlmService service,
                List<String> receivedTokens
        ) {
            Thread requestThread = new Thread(() -> service.askStreaming(
                    List.of(AIChatMessage.user("hi")),
                    new StreamingCallback() {
                        @Override
                        public void onToken(String chunk, String fullText) {
                            receivedTokens.add(chunk);
                        }

                        @Override
                        public void onComplete(LlmResponse response) {
                        }

                        @Override
                        public void onError(Throwable error) {
                        }
                    }
            ));

            requestThread.start();
            return requestThread;
        }

        private boolean await(CountDownLatch latch) {
            try {
                return latch.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
    }
}
