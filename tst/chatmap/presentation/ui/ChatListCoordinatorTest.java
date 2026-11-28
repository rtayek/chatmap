package chatmap.presentation.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.sql.Connection;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import chatmap.application.service.SearchService;
import chatmap.domain.Chat;
import chatmap.domain.Message;
import chatmap.domain.MessageRole;
import chatmap.domain.Source;
import chatmap.infrastructure.persistence.sqlite.ChatRepository;
import chatmap.infrastructure.persistence.sqlite.Database;
import chatmap.infrastructure.persistence.sqlite.MessageRepository;
import chatmap.infrastructure.persistence.sqlite.SearchRepository;

final class ChatListCoordinatorTest {

    @BeforeEach
    void setUp() throws Exception {
        conn = new Database("jdbc:sqlite::memory:").openAndInitialize();
        chats = new ChatRepository(conn);
        messages = new MessageRepository(conn);
        coordinator = new ChatListCoordinator(new SearchService(new SearchRepository(conn)));
    }

    @AfterEach
    void tearDown() throws Exception {
        conn.close();
    }

    @Test
    void loadAllReportsCountAndClearsFilters() throws Exception {
        insertChat("First", "alpha");
        insertChat("Second", "beta");
        coordinator.search("alpha");

        ChatListState.Snapshot snapshot = coordinator.loadAll();

        assertEquals(ChatListMode.allChats, snapshot.currentMode());
        assertEquals("Loaded 2 chats.", snapshot.statusText());
        assertEquals(ChatFilterCriteria.EMPTY, coordinator.filterCriteria());
    }

    @Test
    void searchWithBlankQueryAndNoFilterLoadsAll() throws Exception {
        insertChat("Only", "alpha");

        ChatListState.Snapshot snapshot = coordinator.search("  ");

        assertEquals(ChatListMode.allChats, snapshot.currentMode());
        assertEquals("Loaded 1 chats.", snapshot.statusText());
    }

    @Test
    void searchReportsMatchCount() throws Exception {
        insertChat("First", "shared");
        insertChat("Second", "shared");

        ChatListState.Snapshot snapshot = coordinator.search("shared");

        assertEquals(ChatListMode.searchResults, snapshot.currentMode());
        assertEquals("2 matches", snapshot.statusText());
        assertNull(snapshot.selectedChatId());
    }

    @Test
    void refreshKeepsActiveFilterAndSelectsChat() throws Exception {
        Chat match = insertChat("Match", "target");
        insertChat("Miss", "other");
        coordinator.search("target");

        ChatListState.Snapshot snapshot = coordinator.refresh("Refreshed", match.id());

        assertEquals(ChatListMode.searchResults, snapshot.currentMode());
        assertEquals(List.of(match.id()), snapshot.currentItems().stream().map(item -> item.chatId()).toList());
        assertEquals(match.id(), snapshot.selectedChatId());
        assertEquals("Refreshed", snapshot.statusText());
    }

    @Test
    void resetShowsAllAndSelectsChat() throws Exception {
        Chat first = insertChat("First", "alpha");
        insertChat("Second", "beta");
        coordinator.search("beta");

        ChatListState.Snapshot snapshot = coordinator.reset("Imported First", first.id());

        assertEquals(ChatListMode.allChats, snapshot.currentMode());
        assertEquals(2, snapshot.currentItems().size());
        assertEquals(first.id(), snapshot.selectedChatId());
        assertEquals("Imported First", snapshot.statusText());
        assertEquals(ChatFilterCriteria.EMPTY, coordinator.filterCriteria());
    }

    private Chat insertChat(String title, String text) throws Exception {
        Chat chat = chats.insert(Chat.builder()
                .id(0)
                .source(Source.plainText)
                .title(title)
                .importedAt("2026-11-28T00:00:00Z")
                .archived(false)
                .build());
        messages.insert(new Message(0, chat.id(), MessageRole.unknown, text, 0, null, null));
        return chat;
    }

    private Connection conn;
    private ChatRepository chats;
    private MessageRepository messages;
    private ChatListCoordinator coordinator;
}
