package chatmap.application.port.persistence;

import java.util.List;

import chatmap.domain.SearchOptions;
import chatmap.domain.SearchResult;

/** Application-facing full-text search operations. */
public interface SearchStore {

    List<SearchResult> listResults(SearchOptions options);

    List<SearchResult> searchResultsByMessageText(String query, SearchOptions options);
}
