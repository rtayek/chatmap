package chatmap.application.service;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import chatmap.domain.Chat;
import chatmap.domain.Message;
import chatmap.domain.MessageRole;
import chatmap.domain.Project;
import chatmap.domain.Source;
import chatmap.domain.Tag;
import chatmap.application.model.ImportedChat;
import chatmap.application.port.persistence.StorageException;
import chatmap.application.service.ImportService.Outcome;
import chatmap.application.service.ImportService.PersistResult;
import chatmap.infrastructure.persistence.sqlite.ChatRepository;
import chatmap.infrastructure.persistence.sqlite.Database;
import chatmap.infrastructure.persistence.sqlite.MessageRepository;
import chatmap.infrastructure.persistence.sqlite.ProjectRepository;
import chatmap.infrastructure.persistence.sqlite.TagRepository;

class ImportServiceTest {

    @TempDir
    Path tempDir;

    private Connection conn;
    private ChatRepository chats;
    private MessageRepository messages;
    private ProjectRepository projects;
    private TagRepository tags;
    private ImportService importService;

    @BeforeEach
    void setUp() throws Exception {
        conn = new Database("jdbc:sqlite::memory:").openAndInitialize();
        chats = new ChatRepository(conn);
        messages = new MessageRepository(conn);
        projects = new ProjectRepository(conn);
        tags = new TagRepository(conn);
        importService = new ImportService(chats, messages, new chatmap.infrastructure.importer.DefaultConversationFileReader());
    }

    @AfterEach
    void tearDown() throws Exception {
        if (conn != null) {
            conn.close();
        }
    }

    @Test
    void importsPlainTextFile() throws Exception {
        Path file = tempDir.resolve("notes.txt");
        Files.writeString(file, "Plain text import body");

        Chat chat = importService.importFile(file);

        assertEquals("notes.txt", chat.title());
        assertEquals(Source.plainText, chat.source());
        assertEquals(List.of("Plain text import body"), messages.findByChat(chat.id()).stream().map(Message::text).toList());
    }

    @Test
    void importsMarkdownFile() throws Exception {
        Path file = tempDir.resolve("notes.md");
        Files.writeString(file, "# Markdown Title\n\nMarkdown body");

        Chat chat = importService.importFile(file);

        assertEquals("Markdown Title", chat.title());
        assertEquals(Source.markdown, chat.source());
        assertEquals(List.of(chat), chats.findAll());
    }

    @Test
    void reimportingIdenticalPlainTextFileDoesNotDuplicate() throws Exception {
        Path file = tempDir.resolve("notes.txt");
        Files.writeString(file, "Plain text import body");

        Chat first = importService.importFile(file);
        Chat second = importService.importFile(file);

        assertEquals(first.id(), second.id());
        assertEquals(1, chats.findAll().size());
    }

    @Test
    void reimportingIdenticalMarkdownFileDoesNotDuplicate() throws Exception {
        Path file = tempDir.resolve("notes.md");
        Files.writeString(file, "# Markdown Title\n\nMarkdown body");

        Chat first = importService.importFile(file);
        Chat second = importService.importFile(file);

        assertEquals(first.id(), second.id());
        assertEquals(1, chats.findAll().size());
    }

    @Test
    void repeatedChatGptArrayImportUsesConversationIdentity() throws Exception {
        Path file = tempDir.resolve("conversations.json");
        Files.writeString(file, """
                [
                  {"conversation_id":"first-id","title":"First","current_node":"a",
                   "mapping":{"a":{"parent":null,"message":
                     {"author":{"role":"user"},"content":{"parts":["one"]}}}}},
                  {"id":"second-id","title":"Second","current_node":"b",
                   "mapping":{"b":{"parent":null,"message":
                     {"author":{"role":"user"},"content":{"parts":["two"]}}}}}
                ]
                """);

        Chat firstImport = importService.importFile(file);
        Chat repeatedImport = importService.importFile(file);

        assertEquals(firstImport.id(), repeatedImport.id());
        assertEquals(2, chats.findAll().size());
        Set<String> externalIds = chats.findAll().stream()
                .map(Chat::externalConversationId)
                .collect(Collectors.toSet());
        assertEquals(Set.of("first-id", "second-id"), externalIds);
    }

    @Test
    void providerImportStoresSourceAndExternalIdentity() throws Exception {
        PersistResult result = importService.persist(providerChat(
                Source.chatGptWeb, "abc123", "https://chatgpt.com/c/abc123",
                "Provider title", List.of("hello")));

        assertEquals(Outcome.inserted, result.outcome());
        Chat stored = chats.findById(result.chat().id()).orElseThrow();
        assertEquals(Source.chatGptWeb, stored.source());
        assertEquals("abc123", stored.externalConversationId());
        assertEquals("https://chatgpt.com/c/abc123", stored.sourceUri());
        assertTrue(stored.contentHash().matches("[0-9a-f]{64}"));
        assertEquals(1, messages.findByChat(stored.id()).size());
    }

    @Test
    void unchangedProviderConversationDoesNotInsertDuplicate() throws Exception {
        ImportedChat imported = providerChat(Source.claudeWeb, "claude-1",
                "https://claude.ai/chat/claude-1", "Same title", List.of("same text"));

        PersistResult first = importService.persist(imported);
        PersistResult second = importService.persist(imported);

        assertEquals(Outcome.inserted, first.outcome());
        assertEquals(Outcome.unchanged, second.outcome());
        assertEquals(first.chat().id(), second.chat().id());
        assertEquals(1, chats.findAll().size());
        assertEquals(List.of("same text"), messageTexts(first.chat().id()));
    }

    @Test
    void appendToConversationCreatesNewChatWhenIdentityDoesNotExistYet() throws Exception {
        Chat template = providerChat(Source.claudeCliPrompt, "session-new", null, "First turn",
                List.of()).chat();
        List<Message> firstTurn = List.of(
                new Message(0, 0, MessageRole.user, "First turn", 0, null, null),
                new Message(0, 0, MessageRole.assistant, "First answer", 1, null, null));

        PersistResult result = importService.appendToConversation(template, firstTurn);

        assertEquals(Outcome.inserted, result.outcome());
        assertEquals(1, chats.findAll().size());
        assertEquals(List.of("First turn", "First answer"), messageTexts(result.chat().id()));
    }

    @Test
    void appendToConversationPreservesExistingMessagesAndTitleOnSecondTurn() throws Exception {
        Chat template = providerChat(Source.claudeCliPrompt, "session-existing", null, "First turn",
                List.of()).chat();
        List<Message> firstTurn = List.of(
                new Message(0, 0, MessageRole.user, "First turn", 0, null, null),
                new Message(0, 0, MessageRole.assistant, "First answer", 1, null, null));
        PersistResult first = importService.appendToConversation(template, firstTurn);

        Chat secondTemplate = providerChat(Source.claudeCliPrompt, "session-existing", null, "Second turn",
                List.of()).chat();
        List<Message> secondTurn = List.of(
                new Message(0, 0, MessageRole.user, "Second turn", 0, null, null),
                new Message(0, 0, MessageRole.assistant, "Second answer", 1, null, null));
        PersistResult second = importService.appendToConversation(secondTemplate, secondTurn);

        assertEquals(Outcome.updated, second.outcome());
        assertEquals(first.chat().id(), second.chat().id());
        assertEquals(1, chats.findAll().size());
        assertEquals("First turn", chats.findById(first.chat().id()).orElseThrow().title(),
                "the second turn's title must not overwrite the first turn's");
        assertEquals(List.of("First turn", "First answer", "Second turn", "Second answer"),
                messageTexts(first.chat().id()));
    }

    @Test
    void titleOnlyProviderRefreshKeepsMessagesAndReportsUnchanged() throws Exception {
        PersistResult first = importService.persist(providerChat(Source.claudeWeb, "claude-title",
                "https://claude.ai/chat/claude-title", "Old source title", List.of("same text")));
        List<Message> beforeMessages = messages.findByChat(first.chat().id());

        PersistResult second = importService.persist(providerChat(Source.claudeWeb, "claude-title",
                "https://claude.ai/chat/claude-title", "New source title", List.of("same text")));

        Chat stored = chats.findById(first.chat().id()).orElseThrow();
        assertEquals(Outcome.unchanged, second.outcome());
        assertEquals(first.chat().id(), second.chat().id());
        assertEquals("New source title", stored.title());
        assertEquals(beforeMessages, messages.findByChat(first.chat().id()));
    }

    @Test
    void changedProviderConversationRefreshesTitleMessagesAndPreservesOrganizingState() throws Exception {
        Chat first = importService.persist(providerChat(Source.claudeWeb, "claude-2",
                "https://claude.ai/chat/claude-2", "Source title", List.of("old alpha"))).chat();
        Project project = projects.insert(new Project(0, "Project", null, "2026-01-01T00:00:00Z",
                "2026-01-01T00:00:00Z"));
        Tag tag = tags.insert(new Tag(0, "important"));
        chats.updateTitle(first.id(), "Local title");
        chats.assignProject(first.id(), project.id());
        chats.setArchived(first.id(), true);
        tags.assignToChat(first.id(), tag.id());
        String originalImportedAt = chats.findById(first.id()).orElseThrow().importedAt();

        PersistResult refreshed = importService.persist(providerChat(Source.claudeWeb, "claude-2",
                "https://claude.ai/chat/claude-2", "Changed source title", List.of("new beta")));

        assertEquals(Outcome.updated, refreshed.outcome());
        assertEquals(first.id(), refreshed.chat().id());
        Chat stored = chats.findById(first.id()).orElseThrow();
        assertEquals("Changed source title", stored.title());
        assertEquals(project.id(), stored.projectId());
        assertTrue(stored.archived());
        assertEquals(originalImportedAt, stored.importedAt());
        assertEquals(List.of(tag), tags.findByChat(first.id()));
        assertEquals(List.of("new beta"), messageTexts(first.id()));
        assertTrue(messages.searchText("alpha").isEmpty());
        assertEquals(1, messages.searchText("beta").size());
    }

    @Test
    void identicalTitlesRemainDistinctAcrossProvidersAndProviderIds() throws Exception {
        importService.persist(providerChat(Source.claudeWeb, "same-title-1",
                "https://claude.ai/chat/same-title-1", "Repeated", List.of("a")));
        importService.persist(providerChat(Source.chatGptWeb, "same-title-1",
                "https://chatgpt.com/c/same-title-1", "Repeated", List.of("a")));
        importService.persist(providerChat(Source.claudeWeb, "same-title-2",
                "https://claude.ai/chat/same-title-2", "Repeated", List.of("a")));

        assertEquals(3, chats.findAll().size());
    }

    @Test
    void identityBasedAndContentHashOnlyChatsMayShareContentWithoutColliding() throws Exception {
        // Same source, one with a durable id and one without (Gemini web sometimes can't
        // derive one, see geminiWebWithoutDurableIdUsesHashOnlyForExactDuplicates) --
        // chatsContentHashIndex must not treat these as duplicates just because they
        // share text; it's scoped to externalConversationId IS NULL, matching
        // findBySourceAndContentHash's own scoping.
        PersistResult identified = importService.persist(providerChat(Source.geminiWeb, "ext-1",
                "https://gemini.google.com/app/ext-1", "Identified", List.of("same text")));
        PersistResult identityless = importService.persist(providerChat(Source.geminiWeb, null,
                "https://gemini.google.com/app", "No id", List.of("same text")));

        assertEquals(Outcome.inserted, identified.outcome());
        assertEquals(Outcome.inserted, identityless.outcome());
        assertNotEquals(identified.chat().id(), identityless.chat().id());
        assertEquals(2, chats.findAll().size());
    }

    @Test
    void geminiWebWithoutDurableIdUsesHashOnlyForExactDuplicates() throws Exception {
        ImportedChat first = providerChat(Source.geminiWeb, null, "https://gemini.google.com/app",
                "Gemini", List.of("same"));
        Chat stored = importService.persist(first).chat();
        Chat duplicate = importService.persist(first).chat();
        Chat changed = importService.persist(providerChat(Source.geminiWeb, null,
                "https://gemini.google.com/app", "Gemini", List.of("changed"))).chat();

        assertEquals(stored.id(), duplicate.id());
        assertNotEquals(stored.id(), changed.id());
        assertEquals(2, chats.findAll().size());
    }

    @Test
    void failedNewImportRollsBackChatMessagesAndFts() throws Exception {
        // null text violates the messages.text NOT NULL constraint, forcing a storage failure.
        ImportedChat invalid = providerChatWithMessages(Source.chatGptWeb, "bad-new",
                "https://chatgpt.com/c/bad-new", "Bad",
                List.of(new Message(0, 0, MessageRole.user, "visible before failure", 0, null, null),
                        new Message(0, 0, MessageRole.unknown, null, 1, null, null)));

        assertThrowsStorage(() -> importService.persist(invalid));

        assertTrue(chats.findAll().isEmpty());
        assertTrue(messages.searchText("visible").isEmpty());
    }

    @Test
    void failedRefreshRestoresPriorChatMessagesAndFts() throws Exception {
        Chat first = importService.persist(providerChat(Source.chatGptWeb, "rollback",
                "https://chatgpt.com/c/rollback", "Rollback", List.of("stable original"))).chat();
        String originalHash = chats.findById(first.id()).orElseThrow().contentHash();
        ImportedChat invalidRefresh = providerChatWithMessages(Source.chatGptWeb, "rollback",
                "https://chatgpt.com/c/rollback", "Rollback",
                List.of(new Message(0, 0, MessageRole.user, "replacement partial", 0, null, null),
                        new Message(0, 0, MessageRole.unknown, null, 1, null, null)));

        assertThrowsStorage(() -> importService.persist(invalidRefresh));

        Chat stored = chats.findById(first.id()).orElseThrow();
        assertEquals(originalHash, stored.contentHash());
        assertEquals(List.of("stable original"), messageTexts(first.id()));
        assertEquals(1, messages.searchText("stable").size());
        assertTrue(messages.searchText("replacement").isEmpty());
    }

    @Test
    void successfulImportInsideOuterTransactionCanBeRolledBackByCaller() throws Exception {
        conn.setAutoCommit(false);
        try {
            PersistResult result = importService.persist(providerChat(Source.chatGptWeb, "outer",
                    "https://chatgpt.com/c/outer", "Outer", List.of("outer text")));

            assertEquals(Outcome.inserted, result.outcome());
            assertEquals(1, chats.findAll().size());

            conn.rollback();
        } finally {
            conn.setAutoCommit(true);
        }

        assertTrue(chats.findAll().isEmpty());
        assertTrue(messages.searchText("outer").isEmpty());
    }

    @Test
    void failedImportInsideOuterTransactionKeepsCallerTransactionUsable() throws Exception {
        conn.setAutoCommit(false);
        try {
            Chat survivor = chats.insert(Chat.builder()
                                                 .id(0)
                                                 .projectId(null)
                                                 .source(Source.plainText)
                                                 .title("Survivor")
                                                 .createdAt(null)
                                                 .updatedAt(null)
                                                 .importedAt("2026-08-05T00:00:00Z")
                                                 .archived(false)
                                                 .build());
            ImportedChat invalid = providerChatWithMessages(Source.chatGptWeb, "bad-outer",
                    "https://chatgpt.com/c/bad-outer", "Bad",
                    List.of(new Message(0, 0, MessageRole.user, "partial text", 0, null, null),
                            new Message(0, 0, MessageRole.unknown, null, 1, null, null)));

            assertThrowsStorage(() -> importService.persist(invalid));
            assertEquals(List.of(survivor), chats.findAll());

            conn.rollback();
        } finally {
            conn.setAutoCommit(true);
        }

        assertTrue(chats.findAll().isEmpty());
        assertTrue(messages.searchText("partial").isEmpty());
    }

    private List<String> messageTexts(long chatId) throws SQLException {
        return messages.findByChat(chatId).stream().map(Message::text).toList();
    }

    private static ImportedChat providerChat(Source source, String externalId, String sourceUri,
            String title, List<String> texts) {
        List<Message> messages = new java.util.ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            messages.add(new Message(0, 0, i % 2 == 0 ? MessageRole.user : MessageRole.assistant, texts.get(i), i, null, null));
        }
        return providerChatWithMessages(source, externalId, sourceUri, title, messages);
    }

    private static ImportedChat providerChatWithMessages(Source source, String externalId, String sourceUri,
            String title, List<Message> messages) {
        Chat chat = Chat.builder()
                .id(0)
                .source(source)
                .title(title)
                .importedAt("2026-08-05T00:00:00Z")
                .externalConversationId(externalId)
                .sourceUri(sourceUri)
                .lastImportedAt("2026-08-05T00:00:00Z")
                .build();
        return new ImportedChat(chat, messages);
    }

    private static void assertThrowsStorage(SqlRunnable runnable) {
        org.junit.jupiter.api.Assertions.assertThrows(StorageException.class, runnable::run);
    }

    @FunctionalInterface
    private interface SqlRunnable {
        void run() throws Exception;
    }
}
