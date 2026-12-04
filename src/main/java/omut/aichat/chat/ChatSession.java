package omut.aichat.chat;

import omut.aichat.config.AppConfig;
import omut.aichat.config.AppSettings;
import omut.aichat.service.LlmService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class ChatSession implements ChatCommands {

    private static final Logger log = LoggerFactory.getLogger(ChatSession.class);

    private final AtomicReference<Future<?>> currentRequest = new AtomicReference<>();
    private final AtomicReference<Object> requestToken = new AtomicReference<>();
    private final AtomicBoolean pendingRebuild = new AtomicBoolean(false);

    private final LlmService llmService;
    private final AppConfig config;
    private final ChatDispatcher dispatcher = new ChatDispatcher();
    private final HistoryEditor editor = new HistoryEditor();
    private final Object requestLock = new Object();
    private final ExecutorService chatWorker;

    private final ExecutorService metaWorker = Executors.newSingleThreadExecutor(
            r -> new Thread(r, "meta-worker"));

    public ChatSession(LlmService llmService, AppConfig config) {
        this(llmService, config, Executors.newSingleThreadExecutor(
                r -> new Thread(r, "chat-worker")));
    }

    ChatSession(LlmService llmService, AppConfig config, ExecutorService chatWorker) {
        this.llmService = llmService;
        this.config = config;
        this.chatWorker = chatWorker;

        String prompt = config.systemPrompt();
        if (!prompt.isBlank()) {
            editor.append(AIChatMessage.system(prompt));
        }
    }

    public void addListener(ChatListener listener) {
        dispatcher.add(listener);
    }

    public List<AIChatMessage> getHistory() {
        return editor.snapshot();
    }

    public void checkAvailability() {
        submit(metaWorker, () -> dispatcher.status(llmService.isAvailable()));
    }

    public void send(String userText) {
        if (userText == null || userText.isBlank()) return;
        if (chatWorker.isShutdown()) return;
        if (requestToken.get() != null) return;

        AIChatMessage userMessage = AIChatMessage.user(userText.trim());

        Object token = new Object();
        requestToken.set(token);

        editor.append(userMessage);
        dispatcher.message(userMessage);
        dispatcher.thinkingStarted();

        submitStreamingRequest(token);
    }

    private void submitStreamingRequest(Object token) {
        FutureTask<Void> future = new FutureTask<>(() -> {
            long start = System.nanoTime();
            try {
                List<AIChatMessage> requestHistory =
                        RequestHistoryBuilder.trim(editor.snapshot(), config.historyMaxMessages());
                llmService.askStreaming(requestHistory, new StreamingCallback() {

                    @Override
                    public void onToken(String chunk, String fullText) {
                        if (requestToken.get() != token) return;
                        dispatcher.token(chunk, fullText);
                    }

                    @Override
                    public void onComplete(LlmResponse response) {
                        if (requestToken.get() != token) return;
                        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
                        AIChatMessage assistantMessage = AIChatMessage.assistant(
                                response.text(), response.durationMillis(), currentModel());
                        editor.append(assistantMessage);
                        dispatcher.message(assistantMessage);
                        dispatcher.responseTime(elapsedMillis);
                        dispatcher.tokensPerSecond(response.tokensPerSecond());
                    }

                    @Override
                    public void onError(Throwable error) {
                        if (requestToken.get() != token) return;
                        AIChatMessage errorMsg = AIChatMessage.system(ErrorMessages.humanize(error));
                        editor.append(errorMsg);
                        dispatcher.message(errorMsg);
                    }
                });

            } catch (Exception e) {
                log.error("LLM error", e);
                if (requestToken.get() == token) {
                    AIChatMessage error = AIChatMessage.system(ErrorMessages.humanize(e));
                    editor.append(error);
                    dispatcher.message(error);
                }
            } finally {
                boolean completed;
                synchronized (requestLock) {
                    completed = requestToken.compareAndSet(token, null);
                    if (completed) {
                        currentRequest.set(null);
                    }
                }

                if (completed) {
                    dispatcher.thinkingFinished();
                    applyDeferredRebuild();
                }
            }
            return null;
        });

        synchronized (requestLock) {
            if (requestToken.get() != token) return;
            currentRequest.set(future);
        }

        try {
            chatWorker.execute(future);
        } catch (RejectedExecutionException e) {
            boolean rejected;
            synchronized (requestLock) {
                rejected = requestToken.compareAndSet(token, null);
                if (rejected) {
                    currentRequest.compareAndSet(future, null);
                }
            }

            if (rejected) {
                dispatcher.thinkingFinished();
            }
        }
    }

    public void regenerateLast() {
        if (chatWorker.isShutdown()) return;
        if (requestToken.get() != null) return;

        int lastUserIndex = editor.lastUserIndex();

        if (lastUserIndex < 0) {
            dispatcher.notice("Nothing to regenerate.", NoticeLevel.INFO);
            return;
        }

        editor.cutAfter(lastUserIndex);
        dispatcher.historyChanged();

        Object token = new Object();
        requestToken.set(token);
        dispatcher.thinkingStarted();
        submitStreamingRequest(token);
    }

    @Override
    public void deleteFrom(String messageId) {
        if (messageId == null || messageId.isBlank()) return;
        if (chatWorker.isShutdown()) return;
        if (requestToken.get() != null) {
            dispatcher.notice("Cannot delete while generating.", NoticeLevel.INFO);
            return;
        }

        int idx = editor.indexOf(messageId);
        if (idx < 0) return;
        if (editor.get(idx).role() == AIChatMessage.Role.SYSTEM) return;

        editor.cutFrom(idx);
        dispatcher.historyChanged();
    }

    @Override
    public void editUserMessage(String messageId, String newText) {
        if (messageId == null || messageId.isBlank()) return;
        if (newText == null || newText.isBlank()) return;
        if (chatWorker.isShutdown()) return;
        if (requestToken.get() != null) {
            dispatcher.notice("Cannot edit while generating.", NoticeLevel.INFO);
            return;
        }

        int idx = editor.indexOf(messageId);
        if (idx < 0) return;
        if (editor.get(idx).role() != AIChatMessage.Role.USER) return;

        editor.cutFrom(idx);
        AIChatMessage userMessage = AIChatMessage.user(newText.trim());
        editor.append(userMessage);
        dispatcher.message(userMessage);
        dispatcher.historyChanged();

        Object token = new Object();
        requestToken.set(token);
        dispatcher.thinkingStarted();
        submitStreamingRequest(token);
    }

    public void loadModels() {
        submit(metaWorker, () -> {
            try {
                List<String> models = llmService.listModels();
                dispatcher.modelsLoaded(models);
            } catch (Exception e) {
                log.warn("Failed to load models", e);
                dispatcher.modelsLoaded(List.of());
            }
        });
    }

    public void switchModel(String modelName) {
        if (modelName == null || modelName.isBlank()) {
            dispatcher.notice("Invalid model name.", NoticeLevel.ERROR);
            return;
        }

        if (requestRebuildFailed()) return;

        submit(metaWorker, () -> {
            try {
                llmService.switchModel(modelName);
                config.setSelectedModel(modelName);
                dispatcher.modelChanged(modelName);
            } catch (Exception e) {
                dispatcher.notice("Failed to switch model: " + e.getMessage(), NoticeLevel.ERROR);
            }
        });
    }

    public String currentModel() {
        return llmService.currentModel();
    }

    public void attachFile(String fileName, String content) {
        if (fileName == null || fileName.isBlank()) return;
        if (content == null || content.isBlank()) {
            dispatcher.notice("Attached file is empty: " + fileName, NoticeLevel.ERROR);
            return;
        }

        int max = config.attachMaxChars();
        if (content.length() > max) {
            dispatcher.notice(
                    "File too large: " + content.length() + " chars, limit is " + max, NoticeLevel.ERROR);
            return;
        }

        submit(chatWorker, () -> {
            String text = "[Attached: " + fileName + "]\n\n" + content;
            AIChatMessage attachment = AIChatMessage.system(text);
            editor.append(attachment);
            dispatcher.message(attachment);
            dispatcher.notice("Attached: " + fileName, NoticeLevel.SUCCESS);
        });
    }

    public void clear() {
        submit(chatWorker, () -> {
            editor.clear();
            String prompt = config.systemPrompt();
            if (!prompt.isBlank()) {
                editor.append(AIChatMessage.system(prompt));
            }
            dispatcher.cleared();
            dispatcher.notice("Chat cleared.", NoticeLevel.INFO);
        });
    }

    public void shutdown() {
        cancelLlmRequest();

        chatWorker.shutdownNow();
        metaWorker.shutdownNow();
        try {
            if (!chatWorker.awaitTermination(2, TimeUnit.SECONDS)) {
                log.warn("chat-worker did not terminate within 2 seconds");
            }
            if (!metaWorker.awaitTermination(2, TimeUnit.SECONDS)) {
                log.warn("meta-worker did not terminate within 2 seconds");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        config.shutdown();
    }

    public void cancelCurrentRequest() {
        Future<?> request;

        synchronized (requestLock) {
            Object token = requestToken.get();
            if (token == null) return;

            if (!requestToken.compareAndSet(token, null)) return;

            request = currentRequest.getAndSet(null);

            cancelLlmRequest();

            if (request != null && !request.isDone()) {
                request.cancel(true);
            }
        }

        AIChatMessage cancelNote = AIChatMessage.system("Generation cancelled.");
        editor.append(cancelNote);
        dispatcher.message(cancelNote);
        dispatcher.requestCancelled();
        dispatcher.thinkingFinished();
        applyDeferredRebuild();
    }

    public void applySettings(AppSettings settings) {
        if (settings == null) return;

        if (requestRebuildFailed()) return;

        submit(metaWorker, () -> {
            try {
                config.setTemperature(settings.temperature());
                config.setRequestTimeoutMinutes(settings.requestTimeoutMinutes());
                config.setHistoryMaxMessages(settings.historyMaxMessages());
                config.setAttachMaxChars(settings.attachMaxChars());

                dispatcher.notice("Settings saved.", NoticeLevel.SUCCESS);
                dispatcher.status(llmService.isAvailable());
            } catch (Exception e) {
                dispatcher.notice("Failed to apply settings: " + e.getMessage(),
                        NoticeLevel.ERROR);
            }
        });
    }

    public void switchServer(String serverId) {
        if (serverId == null || serverId.isBlank()) return;

        if (requestRebuildFailed()) return;

        submit(metaWorker, () -> {
            try {
                config.setActiveServer(serverId);

                dispatcher.notice(
                        "Switched to server: " + config.serverName(serverId),
                        NoticeLevel.SUCCESS);
                dispatcher.status(llmService.isAvailable());
            } catch (Exception e) {
                dispatcher.notice("Failed to switch server: " + e.getMessage(),
                        NoticeLevel.ERROR);
            }
        });
    }

    public void switchPrompt(String promptId) {
        if (promptId == null || promptId.isBlank()) return;
        submit(chatWorker, () -> {
            try {
                config.setActivePrompt(promptId);
                applySystemPromptToHistory(config.systemPrompt());
                dispatcher.historyChanged();
                dispatcher.notice(
                        "Switched to prompt: " + config.promptName(promptId),
                        NoticeLevel.SUCCESS);
            } catch (Exception e) {
                dispatcher.notice("Failed to switch prompt: " + e.getMessage(),
                        NoticeLevel.ERROR);
            }
        });
    }

    public void setSystemPrompt(String prompt) {
        submit(chatWorker, () -> {
            try {
                config.setSystemPrompt(prompt);
                applySystemPromptToHistory(config.systemPrompt());
                dispatcher.historyChanged();
                dispatcher.notice("System prompt updated.", NoticeLevel.SUCCESS);
            } catch (Exception e) {
                dispatcher.notice("Failed to update system prompt: " + e.getMessage(),
                        NoticeLevel.ERROR);
            }
        });
    }

    private void applySystemPromptToHistory(String text) {
        boolean hasSystem = !editor.isEmpty()
                && editor.first().role() == AIChatMessage.Role.SYSTEM;

        if (text == null || text.isBlank()) {
            if (hasSystem) editor.removeFirst();
        } else {
            if (hasSystem) {
                editor.set(0, AIChatMessage.system(text));
            } else {
                editor.prepend(AIChatMessage.system(text));
            }
        }
    }

    private synchronized boolean requestRebuildFailed() {
        if (requestToken.get() != null) {
            pendingRebuild.set(true);
            return false;
        }

        try {
            llmService.rebuildModel();
            return false;
        } catch (Exception e) {
            log.error("Failed to rebuild model synchronously", e);
            dispatcher.notice("Failed to rebuild model: " + e.getMessage(), NoticeLevel.ERROR);
            return true;
        }
    }

    private synchronized void applyDeferredRebuild() {
        if (pendingRebuild.compareAndSet(true, false)) {
            try {
                llmService.rebuildModel();
                log.info("Applied deferred model rebuild.");
            } catch (Exception e) {
                log.error("Failed to apply deferred model rebuild", e);
            }
        }
    }

    private void submit(ExecutorService pool, Runnable task) {
        if (pool.isShutdown()) return;
        try {
            pool.submit(task);
        } catch (RejectedExecutionException e) {
            log.warn("Task rejected — {} is shutting down", pool == chatWorker ? "chatWorker" : "metaWorker");
        }
    }

    private void cancelLlmRequest() {
        try {
            llmService.cancelCurrentRequest();
        } catch (RuntimeException e) {
            log.warn("Failed to cancel active LLM streaming request", e);
        }
    }
}
