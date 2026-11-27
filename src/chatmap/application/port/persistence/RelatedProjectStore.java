package chatmap.application.port.persistence;

import java.util.List;

import chatmap.domain.Chat;
import chatmap.domain.Project;

/** Application-facing persistence operations for chat related-project links. */
public interface RelatedProjectStore {

    void assignToChat(long chatId, long projectId);

    void removeFromChat(long chatId, long projectId);

    List<Project> findByChat(long chatId);

    List<Chat> findChatsByProject(long projectId);
}
