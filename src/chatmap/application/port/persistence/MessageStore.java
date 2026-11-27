package chatmap.application.port.persistence;

import java.util.List;
import java.util.Map;

import chatmap.domain.Message;

/** Application-facing persistence operations for messages. */
public interface MessageStore {

    void insertAll(List<Message> messages);

    void deleteByChat(long chatId);

    List<Message> findByChat(long chatId);

    Map<Long, List<Message>> findByChatIds(List<Long> chatIds);
}
