-- ChatMap SQLite schema
-- Loaded and executed by chatmap.infrastructure.persistence.sqlite.Database.
--
-- NOTE: PRAGMA foreign_keys is a per-connection setting in SQLite and is
-- enabled by Database.java on every connection. It cannot be set here once
-- and persist.
--
-- Statements are separated by ';' at end of line. Database.java splits on
-- that, so keep one statement per semicolon and avoid ';' inside literals.

CREATE TABLE IF NOT EXISTS projects (
    id          INTEGER PRIMARY KEY,
    name        TEXT NOT NULL,
    description TEXT,
    repositoryPath TEXT,
    localPath TEXT,
    remoteUrl TEXT,
    createdAt   TEXT NOT NULL,
    updatedAt   TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS chats (
    id          INTEGER PRIMARY KEY,
    projectId   INTEGER REFERENCES projects(id) ON DELETE SET NULL,
    source      TEXT NOT NULL,
    title       TEXT NOT NULL,
    createdAt   TEXT,
    updatedAt   TEXT,
    importedAt  TEXT NOT NULL,
    archived    INTEGER NOT NULL DEFAULT 0,
    externalConversationId TEXT,
    sourceUri   TEXT,
    contentHash TEXT,
    sourceUpdatedAt TEXT,
    lastImportedAt TEXT,
    originatedBy TEXT NOT NULL DEFAULT 'IMPORTED',
    providerId TEXT,
    modelTargetId TEXT,
    providerModelName TEXT,
    providerSessionId TEXT
);

CREATE INDEX IF NOT EXISTS chatsProjectIndex ON chats(projectId);

CREATE TABLE IF NOT EXISTS messages (
    id        INTEGER PRIMARY KEY,
    chatId    INTEGER NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
    role      TEXT NOT NULL,
    text      TEXT NOT NULL,
    sequence  INTEGER NOT NULL,
    timestamp TEXT,
    rawJson   TEXT
);

CREATE INDEX IF NOT EXISTS messagesChatIndex ON messages(chatId, sequence);

CREATE TABLE IF NOT EXISTS tags (
    id   INTEGER PRIMARY KEY,
    name TEXT NOT NULL UNIQUE COLLATE NOCASE
);

CREATE INDEX IF NOT EXISTS tagsNameIndex ON tags(name COLLATE NOCASE);

CREATE TABLE IF NOT EXISTS chatTags (
    chatId INTEGER NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
    tagId  INTEGER NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
    PRIMARY KEY (chatId, tagId)
);

CREATE INDEX IF NOT EXISTS chatTagsTagIndex ON chatTags(tagId);

CREATE TABLE IF NOT EXISTS chatRelatedProjects (
    chatId    INTEGER NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
    projectId INTEGER NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    PRIMARY KEY (chatId, projectId)
);

CREATE INDEX IF NOT EXISTS chatRelatedProjectsProjectIndex ON chatRelatedProjects(projectId);

-- LLM-generated summaries. Derived artifacts only: never referenced by
-- messages.text or used to rewrite it. A chat may accumulate more than one
-- summary row over time (e.g. regenerated later, or by a different backend).
CREATE TABLE IF NOT EXISTS chatSummaries (
    id           INTEGER PRIMARY KEY,
    chatId       INTEGER NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
    summary      TEXT NOT NULL,
    generatedBy  TEXT NOT NULL,
    generatedAt  TEXT NOT NULL,
    contentHash  TEXT
);

CREATE INDEX IF NOT EXISTS chatSummariesChatIndex ON chatSummaries(chatId, generatedAt);

CREATE TABLE IF NOT EXISTS promptRoutes (
    id INTEGER PRIMARY KEY,
    chatId INTEGER NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
    chatMapProjectIdentity TEXT NOT NULL,
    workingProjectId INTEGER REFERENCES projects(id) ON DELETE SET NULL,
    workingProjectIdentity TEXT NOT NULL,
    conversationId TEXT NOT NULL,
    repositoryPath TEXT,
    classification TEXT NOT NULL,
    classificationConfidence REAL NOT NULL,
    classificationReasons TEXT NOT NULL,
    routeProviderId TEXT NOT NULL,
    routeModelTargetId TEXT NOT NULL,
    providerModelName TEXT,
    providerSessionId TEXT,
    requestStatus TEXT NOT NULL,
    createdAt TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS promptRoutesConversationIndex
ON promptRoutes(workingProjectIdentity, conversationId, id);

CREATE TABLE IF NOT EXISTS workerAssignments (
    id INTEGER PRIMARY KEY,
    predecessorSessionId INTEGER REFERENCES workerSessions(id) ON DELETE SET NULL,
    task TEXT NOT NULL,
    contextAndFiles TEXT NOT NULL,
    availableTools TEXT NOT NULL,
    constraintsAndPermissions TEXT NOT NULL,
    definitionOfDone TEXT NOT NULL,
    escalationBehavior TEXT NOT NULL,
    createdAt TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS workerAssignmentsPredecessorIndex
ON workerAssignments(predecessorSessionId, id);

CREATE TABLE IF NOT EXISTS workerSessions (
    id INTEGER PRIMARY KEY,
    assignmentId INTEGER NOT NULL REFERENCES workerAssignments(id) ON DELETE CASCADE,
    workerIdentity TEXT NOT NULL,
    lifecycleState TEXT NOT NULL,
    createdAt TEXT NOT NULL,
    updatedAt TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS workerSessionsAssignmentIndex
ON workerSessions(assignmentId, id);

CREATE TABLE IF NOT EXISTS workerLifecycleEvents (
    id INTEGER PRIMARY KEY,
    sessionId INTEGER NOT NULL REFERENCES workerSessions(id) ON DELETE CASCADE,
    fromState TEXT NOT NULL,
    toState TEXT NOT NULL,
    question TEXT,
    reason TEXT,
    partialWork TEXT,
    createdAt TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS workerLifecycleEventsSessionIndex
ON workerLifecycleEvents(sessionId, id);

CREATE TABLE IF NOT EXISTS workerArtifacts (
    id INTEGER PRIMARY KEY,
    sessionId INTEGER NOT NULL REFERENCES workerSessions(id) ON DELETE CASCADE,
    label TEXT NOT NULL,
    location TEXT NOT NULL,
    description TEXT,
    createdAt TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS workerArtifactsSessionIndex
ON workerArtifacts(sessionId, id);

CREATE TABLE IF NOT EXISTS workerSemanticHandoffs (
    id INTEGER PRIMARY KEY,
    sessionId INTEGER NOT NULL UNIQUE REFERENCES workerSessions(id) ON DELETE CASCADE,
    workCompleted TEXT NOT NULL,
    decisionsAndReasons TEXT NOT NULL,
    artifactsAndLocations TEXT NOT NULL,
    unresolvedProblems TEXT NOT NULL,
    requiredUserDecisions TEXT NOT NULL,
    recommendedNextAction TEXT NOT NULL,
    successorTask TEXT,
    successorContextAndFiles TEXT,
    successorAvailableTools TEXT,
    successorConstraintsAndPermissions TEXT,
    successorDefinitionOfDone TEXT,
    successorEscalationBehavior TEXT,
    createdAt TEXT NOT NULL
);

-- ---------------------------------------------------------------------------
-- Full-text search: external-content FTS5 table over messages.text.
--
-- The durable text lives in `messages`; `messageFts` is only an index.
-- With content='messages', FTS5 reads row content from the messages table,
-- so the index must be kept in sync via the triggers below.
--
-- IMPORTANT: for external-content tables, deletions/updates must go through
-- the special 'delete' command:
--   INSERT INTO messageFts(messageFts, rowid, text) VALUES('delete', ...)
-- A plain DELETE FROM messageFts does NOT work correctly.
-- ---------------------------------------------------------------------------

CREATE VIRTUAL TABLE IF NOT EXISTS messageFts USING fts5(
    text,
    content='messages',
    content_rowid='id'
);

CREATE TRIGGER IF NOT EXISTS messagesAfterInsert AFTER INSERT ON messages BEGIN
    INSERT INTO messageFts(rowid, text) VALUES (new.id, new.text);
END;

CREATE TRIGGER IF NOT EXISTS messagesAfterDelete AFTER DELETE ON messages BEGIN
    INSERT INTO messageFts(messageFts, rowid, text) VALUES ('delete', old.id, old.text);
END;

CREATE TRIGGER IF NOT EXISTS messagesAfterUpdate AFTER UPDATE OF text ON messages BEGIN
    INSERT INTO messageFts(messageFts, rowid, text) VALUES ('delete', old.id, old.text);
    INSERT INTO messageFts(rowid, text) VALUES (new.id, new.text);
END;

CREATE TABLE IF NOT EXISTS ledgerJournal (
    sequence INTEGER PRIMARY KEY,
    recordedAt TEXT NOT NULL,
    origin TEXT NOT NULL CHECK (origin IN ('recorded', 'backfilled')),
    entity TEXT NOT NULL,
    entityId INTEGER NOT NULL,
    operation TEXT NOT NULL CHECK (operation IN ('insert', 'update')),
    previousHash TEXT NOT NULL UNIQUE,
    payload TEXT NOT NULL,
    entryHash TEXT NOT NULL UNIQUE
);

CREATE TRIGGER IF NOT EXISTS ledgerJournalNoUpdate BEFORE UPDATE ON ledgerJournal BEGIN
    SELECT RAISE(ABORT, 'ledgerJournal is append-only');
END;

CREATE TRIGGER IF NOT EXISTS ledgerJournalNoDelete BEFORE DELETE ON ledgerJournal BEGIN
    SELECT RAISE(ABORT, 'ledgerJournal is append-only');
END;
