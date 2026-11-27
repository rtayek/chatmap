package chatmap.application.port.persistence;

import java.util.List;
import java.util.Optional;

import chatmap.domain.PromptRouteRecord;

/** Application-facing persistence operations for routed prompt metadata. */
public interface PromptRouteStore {
    PromptRouteRecord insert(PromptRouteRecord record);

    Optional<PromptRouteRecord> findByChatId(long chatId);

    List<PromptRouteRecord> findByWorkingProjectIdAndConversation(long workingProjectId, String conversationId);

    List<PromptRouteRecord> findByWorkingProjectAndConversation(String workingProjectIdentity, String conversationId);
}
