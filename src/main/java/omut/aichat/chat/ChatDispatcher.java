package omut.aichat.chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.ObjDoubleConsumer;
import java.util.function.ObjLongConsumer;

/**
 * Broadcasts chat events to registered {@link ChatListener}s.
 * <p>
 * Holds the listener list and the failure-isolation logic that used
 * to live in {@link ChatSession}. Every {@code notifyXxx} method on
 * ChatSession has a counterpart here without the prefix.
 * <p>
 * Thread-safe: listeners may be added while events are dispatched.
 * A listener that throws does not prevent other listeners from
 * receiving the same event.
 */
public class ChatDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ChatDispatcher.class);

    private static final Consumer<ChatListener> HISTORY_CHANGED = ChatListener::onHistoryChanged;
    private static final Consumer<ChatListener> THINKING_STARTED = ChatListener::onThinkingStarted;
    private static final Consumer<ChatListener> THINKING_FINISHED = ChatListener::onThinkingFinished;
    private static final Consumer<ChatListener> CLEARED = ChatListener::onCleared;
    private static final Consumer<ChatListener> REQUEST_CANCELLED = ChatListener::onRequestCancelled;

    private static final BiConsumer<ChatListener, AIChatMessage> MESSAGE = ChatListener::onMessage;
    private static final BiConsumer<ChatListener, List<String>> MODELS_LOADED = ChatListener::onModelsLoaded;
    private static final BiConsumer<ChatListener, String> MODEL_CHANGED = ChatListener::onModelChanged;

    private static final BooleanAction STATUS_CHANGED = ChatListener::onStatusChanged;
    private static final ObjLongConsumer<ChatListener> RESPONSE_TIME = ChatListener::onResponseTime;
    private static final ObjDoubleConsumer<ChatListener> TOKENS_PER_SECOND = ChatListener::onTokensPerSecond;

    private static final TokenAction TOKEN = ChatListener::onToken;
    private static final NoticeAction NOTICE = ChatListener::onNotice;

    private final List<ChatListener> listeners = new CopyOnWriteArrayList<>();

    public void add(ChatListener listener) {
        listeners.add(listener);
    }

    public void message(AIChatMessage m) {
        dispatch(MESSAGE, m);
    }

    public void historyChanged() {
        dispatch(HISTORY_CHANGED);
    }

    public void thinkingStarted() {
        dispatch(THINKING_STARTED);
    }

    public void thinkingFinished() {
        dispatch(THINKING_FINISHED);
    }

    public void status(boolean available) {
        dispatchStatus(available);
    }

    public void cleared() {
        dispatch(CLEARED);
    }

    public void modelsLoaded(List<String> models) {
        dispatch(MODELS_LOADED, models);
    }

    public void modelChanged(String modelName) {
        dispatch(MODEL_CHANGED, modelName);
    }

    public void responseTime(long millis) {
        dispatchResponseTime(millis);
    }

    public void tokensPerSecond(double tps) {
        dispatchTokensPerSecond(tps);
    }

    public void requestCancelled() {
        dispatch(REQUEST_CANCELLED);
    }

    public void token(String chunk, String fullText) {
        dispatchToken(chunk, fullText);
    }

    public void notice(String text, NoticeLevel level) {
        dispatchNotice(text, level);
    }

    private void dispatch(Consumer<ChatListener> action) {
        for (ChatListener listener : listeners) {
            try {
                action.accept(listener);
            } catch (Exception e) {
                log.warn("Listener failed", e);
            }
        }
    }

    private <T> void dispatch(BiConsumer<ChatListener, T> action, T argument) {
        for (ChatListener listener : listeners) {
            try {
                action.accept(listener, argument);
            } catch (Exception e) {
                log.warn("Listener failed", e);
            }
        }
    }

    private void dispatchStatus(boolean available) {
        for (ChatListener listener : listeners) {
            try {
                STATUS_CHANGED.accept(listener, available);
            } catch (Exception e) {
                log.warn("Listener failed", e);
            }
        }
    }

    private void dispatchResponseTime(long millis) {
        for (ChatListener listener : listeners) {
            try {
                RESPONSE_TIME.accept(listener, millis);
            } catch (Exception e) {
                log.warn("Listener failed", e);
            }
        }
    }

    private void dispatchTokensPerSecond(double tps) {
        for (ChatListener listener : listeners) {
            try {
                TOKENS_PER_SECOND.accept(listener, tps);
            } catch (Exception e) {
                log.warn("Listener failed", e);
            }
        }
    }

    private void dispatchToken(String chunk, String fullText) {
        for (ChatListener listener : listeners) {
            try {
                TOKEN.accept(listener, chunk, fullText);
            } catch (Exception e) {
                log.warn("Listener failed", e);
            }
        }
    }

    private void dispatchNotice(String text, NoticeLevel level) {
        for (ChatListener listener : listeners) {
            try {
                NOTICE.accept(listener, text, level);
            } catch (Exception e) {
                log.warn("Listener failed", e);
            }
        }
    }

    @FunctionalInterface
    private interface BooleanAction {
        void accept(ChatListener listener, boolean value);
    }

    @FunctionalInterface
    private interface TokenAction {
        void accept(ChatListener listener, String chunk, String fullText);
    }

    @FunctionalInterface
    private interface NoticeAction {
        void accept(ChatListener listener, String text, NoticeLevel level);
    }
}
