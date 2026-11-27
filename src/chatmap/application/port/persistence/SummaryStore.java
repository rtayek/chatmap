package chatmap.application.port.persistence;

import java.util.Optional;

import chatmap.domain.ChatSummary;

/** Application-facing persistence operations for generated summaries. */
public interface SummaryStore {

    ChatSummary insert(ChatSummary summary);

    Optional<ChatSummary> findLatestForChat(long chatId);
}
