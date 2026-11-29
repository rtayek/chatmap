package chatmap.presentation.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import chatmap.application.port.persistence.SearchStore;
import chatmap.application.service.SearchService;
import chatmap.domain.Chat;
import chatmap.domain.SearchOptions;
import chatmap.domain.SearchResult;
import chatmap.domain.Source;

final class ChatListCoordinatorConcurrencyTest {

    @Test
    void refreshQueryInFlightCannotOverwriteNewerFilter() throws Exception {
        ChatListCoordinator coordinator = new ChatListCoordinator(new SearchService(store));

        store.blockNextQuery.set(true);
        Thread backendRefresh = start(() -> coordinator.refresh("Summarized", inside.chatId()));
        assertTrue(store.queryEntered.await(2, TimeUnit.SECONDS), "refresh query should start");

        Thread userFilter = start(() -> coordinator.filter(criteria -> criteria.withProjectId(projectId)));
        awaitBlockedOrDone(userFilter);

        store.releaseQuery.countDown();
        backendRefresh.join(2000);
        userFilter.join(2000);

        ChatListState.Snapshot finalState = coordinator.snapshot();
        assertEquals(List.of(inside.chatId()), finalState.currentItems().stream().map(SearchResult::chatId).toList());
        assertEquals("1 chat", finalState.statusText());
    }

    private static Thread start(Runnable work) {
        Thread thread = new Thread(work);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static void awaitBlockedOrDone(Thread thread) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (thread.isAlive() && thread.getState() != Thread.State.BLOCKED && System.nanoTime() < deadline) {
            Thread.sleep(5);
        }
    }

    private static SearchResult result(long id) {
        return new SearchResult(Chat.builder()
                .id(id)
                .source(Source.plainText)
                .title("chat " + id)
                .importedAt("2026-11-28T00:00:00Z")
                .archived(false)
                .build(), null, List.of(), null);
    }

    private static final class GatedStore implements SearchStore {

        @Override
        public List<SearchResult> listResults(SearchOptions options) {
            if (blockNextQuery.getAndSet(false)) {
                queryEntered.countDown();
                await(releaseQuery);
            }
            return options.projectId() == null ? List.of(inside, outside) : List.of(inside);
        }

        @Override
        public List<SearchResult> searchResultsByMessageText(String query, SearchOptions options) {
            return listResults(options);
        }

        private static void await(CountDownLatch latch) {
            try {
                latch.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }

        private final AtomicBoolean blockNextQuery = new AtomicBoolean();
        private final CountDownLatch queryEntered = new CountDownLatch(1);
        private final CountDownLatch releaseQuery = new CountDownLatch(1);
    }

    private static final long projectId = 7;
    private static final SearchResult inside = result(1);
    private static final SearchResult outside = result(2);
    private final GatedStore store = new GatedStore();
}
