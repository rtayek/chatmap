package chatmap.presentation.ui;

import java.util.List;
import java.util.function.UnaryOperator;

import chatmap.application.service.SearchService;
import chatmap.application.support.Locks;
import chatmap.domain.SearchResult;

/**
 * Owns the chat list and its active filter, re-querying search after each change.
 *
 * <p>INVARIANT: {@link #stateLock} is never held during a search query. Queries run
 * first and only the state update is locked, so a repository connection lock is
 * never acquired while holding this one.
 */
final class ChatListCoordinator {

    ChatListCoordinator(SearchService searchService) {
        this.searchService = searchService;
    }

    ChatFilterCriteria filterCriteria() {
        return locked(() -> filterCriteria);
    }

    ChatListState.Snapshot loadAll() {
        List<SearchResult> results = allChats();
        return locked(() -> {
            filterCriteria = ChatFilterCriteria.EMPTY;
            return listState.showAll(results, "Loaded " + results.size() + " chats.");
        });
    }

    ChatListState.Snapshot reset(String statusText) {
        List<SearchResult> results = allChats();
        return locked(() -> {
            filterCriteria = ChatFilterCriteria.EMPTY;
            return listState.showAll(results, statusText);
        });
    }

    ChatListState.Snapshot reset(String statusText, long selectedChatId) {
        List<SearchResult> results = allChats();
        return locked(() -> {
            filterCriteria = ChatFilterCriteria.EMPTY;
            listState.showAll(results, statusText);
            return listState.select(selectedChatId);
        });
    }

    ChatListState.Snapshot search(String query) {
        ChatFilterCriteria criteria = refine(current -> current.withQuery(query));
        if (criteria.isEmpty()) {
            return loadAll();
        }
        List<SearchResult> matches = matching(criteria);
        return locked(() -> listState.showSearchResults(matches, matchStatus(matches.size())));
    }

    ChatListState.Snapshot filter(UnaryOperator<ChatFilterCriteria> refinement) {
        List<SearchResult> matches = matching(refine(refinement));
        return locked(() -> listState.showSearchResults(matches, filterStatus(matches.size())));
    }

    ChatListState.Snapshot refresh(String statusText, long selectedChatId) {
        List<SearchResult> matches = matching(filterCriteria());
        return locked(() -> {
            if (filterCriteria.isEmpty()) {
                listState.showAll(matches, statusText);
            } else {
                listState.showSearchResults(matches, statusText);
            }
            return listState.select(selectedChatId);
        });
    }

    ChatListState.Snapshot select(long chatId) {
        return locked(() -> listState.select(chatId));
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
    private final Object stateLock = new Object();
    private ChatFilterCriteria filterCriteria = ChatFilterCriteria.EMPTY;
}
