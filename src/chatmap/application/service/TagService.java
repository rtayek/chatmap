package chatmap.application.service;

import java.util.List;
import java.util.Optional;

import chatmap.application.port.persistence.ChatStore;
import chatmap.application.port.persistence.TagStore;
import chatmap.domain.Chat;
import chatmap.domain.Tag;

/** Coordinates tag management without exposing SQL to callers. */
public final class TagService {

    private final TagStore tags;
    private final ChatStore chats;

    public TagService(TagStore tags, ChatStore chats) {
        this.tags = tags;
        this.chats = chats;
    }

    public Tag create(Tag tag) {
        return tags.insert(tag);
    }

    public Optional<Tag> findById(long tagId) {
        return tags.findById(tagId);
    }

    public Optional<Tag> findByName(String name) {
        return tags.findByName(name);
    }

    public List<Tag> listAll() {
        return tags.findAll();
    }

    public void update(Tag tag) {
        tags.update(tag);
    }

    public void delete(long tagId) {
        tags.delete(tagId);
    }

    public void addToChat(long chatId, long tagId) {
        tags.assignToChat(chatId, tagId);
    }

    public void removeFromChat(long chatId, long tagId) {
        tags.removeFromChat(chatId, tagId);
    }

    public List<Tag> listForChat(long chatId) {
        return tags.findByChat(chatId);
    }

    public List<Chat> listChats(long tagId) {
        return chats.findByTag(tagId);
    }
}
