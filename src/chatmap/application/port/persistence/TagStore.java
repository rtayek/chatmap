package chatmap.application.port.persistence;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import chatmap.domain.Tag;

/** Application-facing persistence operations for tags. */
public interface TagStore {

    Tag insert(Tag tag);

    Optional<Tag> findById(long id);

    Optional<Tag> findByName(String name);

    List<Tag> findAll();

    void update(Tag tag);

    void delete(long id);

    void assignToChat(long chatId, long tagId);

    void removeFromChat(long chatId, long tagId);

    List<Tag> findByChat(long chatId);

    Map<Long, List<Tag>> findByChatIds(List<Long> chatIds);
}
