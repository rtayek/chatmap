package chatmap.application.port.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import chatmap.domain.Chat;
import chatmap.domain.ConversationCandidate;
import chatmap.domain.Source;

/** Application-facing persistence operations for chats. */
public interface ChatStore {

    TransactionManager transactions();

    Chat insert(Chat chat);

    Optional<Chat> findById(long id);

    List<Chat> findAll();

    Optional<Chat> findMostRecent();

    void assignProject(long id, Long projectId);

    List<Chat> findByProject(long projectId);

    List<Chat> findByTag(long tagId);

    Optional<Chat> findByExternalIdentity(Source source, String externalConversationId);

    Optional<Chat> findByPromptSession(String providerId, String modelTargetId, String providerSessionId);

    Optional<Chat> findByPromptSession(long projectId, String providerId, String modelTargetId,
            String providerSessionId);

    List<String> findPromptSessions(String providerId, String modelTargetId);

    Map<String, Long> findImportedIdsByExternalIdentity(Collection<ConversationCandidate> candidates);

    Optional<Chat> findBySourceAndContentHash(Source source, String contentHash);

    Chat updateImportMetadata(long id, String title, String sourceUri, String contentHash,
            String sourceUpdatedAt, String lastImportedAt);

    Chat updateFromSource(long id, Source source, String title, String createdAt, String updatedAt,
            String externalConversationId, String sourceUri, String contentHash,
            String sourceUpdatedAt, String lastImportedAt);

    static String identityKey(Source source, String externalConversationId) {
        return source.dbValue() + "\u001f" + externalConversationId;
    }
}
