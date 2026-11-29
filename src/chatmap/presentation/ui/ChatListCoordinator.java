package chatmap.presentation.ui;

import java.util.List;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import chatmap.application.service.SearchService;
import chatmap.application.support.Locks;
import chatmap.domain.SearchResult;

/**
 * Owns the chat list and its active filter, re-querying search after each change.
 *
 * <p>Every operation that queries holds {@link #operationLock} from reading the criteria
 * through applying the results, so a slow query cannot overwrite the results of a
 * newer criteria change. Lock order is {@code operationLock} then the repository
 * connection lock; no repository or transaction code calls back into presentation.
 *
 * <p>INVARIANT: {@link #stateLock} is never held during a search query, so the
 * query-free {@link #select} and {@link #snapshot} never wait behind one.
 */
final class ChatListCoordinator {

    ChatListCoordinator(SearchService searchService) {
        this.searchService = searchService;
    }

    ChatFilterCriteria filterCriteria() {
        return locked(() -> filterCriteria);
    }

    ChatListState.Snapshot loadAll() {
        return serialized(() -> {
            List<SearchResult> results = allChats();
            return locked(() -> {
                filterCriteria = ChatFilterCriteria.EMPTY;
                return listState.showAll(results, "Loaded " + results.size() + " chats.");
            });
        });
    }

    ChatListState.Snapshot reset(String statusText) {
        return serialized(() -> {
            List<SearchResult> results = allChats();
            return locked(() -> {
                filterCriteria = ChatFilterCriteria.EMPTY;
                return listState.showAll(results, statusText);
            });
        });
    }

    ChatListState.Snapshot reset(String statusText, long selectedChatId) {
        return serialized(() -> {
            List<SearchResult> results = allChats();
            return locked(() -> {
                filterCriteria = ChatFilterCriteria.EMPTY;
                listState.showAll(results, statusText);
                return listState.select(selectedChatId);
            });
        });
    }

    ChatListState.Snapshot search(String query) {
        return serialized(() -> {
            ChatFilterCriteria criteria = refine(current -> current.withQuery(query));
            if (criteria.isEmpty()) {
                return loadAll();
            }
            List<SearchResult> matches = matching(criteria);
            return locked(() -> listState.showSearchResults(matches, matchStatus(matches.size())));
        });
    }

    ChatListState.Snapshot filter(UnaryOperator<ChatFilterCriteria> refinement) {
        return serialized(() -> {
            List<SearchResult> matches = matching(refine(refinement));
            return locked(() -> listState.showSearchResults(matches, filterStatus(matches.size())));
        });
    }

    ChatListState.Snapshot refresh(String statusText, long selectedChatId) {
        return serialized(() -> {
            List<SearchResult> matches = matching(filterCriteria());
            return locked(() -> {
                if (filterCriteria.isEmpty()) {
                    listState.showAll(matches, statusText);
                } else {
                    listState.showSearchResults(matches, statusText);
                }
                return listState.select(selectedChatId);
            });
        });
    }

    ChatListState.Snapshot select(long chatId) {
        return locked(() -> listState.select(chatId));
    }

    ChatListState.Snapshot snapshot() {
        return locked(listState::snapshot);
    }

    private ChatFilterCriteria refine(UnaryOperator<ChatFilterCriteria> refinement) {
        return locked(() -> {
            filterCriteria = refinement.apply(filterCriteria);
            return filterCriteria;
        });
    }

    private List<SearchResult> allChats() {
        return searchService.searchResults("");
    }

    private List<SearchResult> matching(ChatFilterCriteria criteria) {
        return searchService.searchResults(criteria.query(), criteria.toSearchOptions());
    }

    private <T, E extends Exception> T locked(Locks.Work<T, E> work) throws E {
        return Locks.locked(stateLock, work);
    }

    private <T> T serialized(Supplier<T> operation) {
        synchronized (operationLock) {
            return operation.get();
        }
    }

    private static String matchStatus(int matches) {
        return countLabel(matches, "No matches", "1 match", " matches");
    }

    private static String filterStatus(int matches) {
        return countLabel(matches, "No chats", "1 chat", " chats");
    }

    /** Pluralized count label: {@code none} at 0, {@code singular} at 1, else {@code count + plural}. */
    private static String countLabel(int count, String none, String singular, String plural) {
        if (count == 0) {
            return none;
        }
        if (count == 1) {
            return singular;
        }
        return count + plural;
    }

    private final SearchService searchService;
    private final ChatListState listState = new ChatListState();
    private final Object operationLock = new Object();
    private final Object stateLock = new Object();
    private ChatFilterCriteria filterCriteria = ChatFilterCriteria.EMPTY;
}
