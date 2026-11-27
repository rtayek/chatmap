package chatmap.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import chatmap.application.port.persistence.SearchStore;
import chatmap.domain.Chat;
import chatmap.domain.SearchOptions;
import chatmap.domain.SearchResult;

/** Coordinates search without exposing SQL to callers. */
public final class SearchService {

    private final SearchStore search;

    public SearchService(SearchStore search) {
        this.search = search;
    }

    public List<Chat> searchChats(String query) {
        return searchChats(query, SearchOptions.none());
    }

    public List<Chat> searchChats(String query, SearchOptions options) {
        return searchResults(query, options).stream()
                .map(SearchResult::chat)
                .toList();
    }

    public List<SearchResult> searchResults(String query) {
        return searchResults(query, SearchOptions.none());
    }

    public List<SearchResult> searchResults(String query, SearchOptions options) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            return search.listResults(options);
        }
        return search.searchResultsByMessageText(toFtsPrefixQuery(trimmed), options);
    }

    private static String toFtsPrefixQuery(String query) {
        List<String> tokens = new ArrayList<>();
        for (String token : query.toLowerCase(Locale.ROOT).split("[^\\p{Alnum}]+")) {
            if (!token.isBlank()) {
                tokens.add(token + "*");
            }
        }
        if (tokens.isEmpty()) {
            return "";
        }
        return String.join(" OR ", tokens);
    }
}
