package chatmap.infrastructure.persistence.sqlite;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import chatmap.application.port.persistence.ProjectStore;
import chatmap.domain.Project;

/** CRUD for projects. Holds a Connection supplied by the caller; does not own it. */
public final class ProjectRepository implements ProjectStore {

    private final Connection conn;

    public ProjectRepository(Connection conn) {
        this.conn = conn;
    }

    public Project insert(Project project) {
        return SqliteStorage.call(() -> {
            synchronized (conn) {
            String sql = "INSERT INTO projects (name, description, repositoryPath, localPath, remoteUrl, "
                    + "createdAt, updatedAt) VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, project.name());
                ps.setString(2, project.description());
                ps.setString(3, project.repositoryPath());
                ps.setString(4, project.localPath());
                ps.setString(5, project.remoteUrl());
                ps.setString(6, project.createdAt());
                ps.setString(7, project.updatedAt());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    return new Project(keys.getLong(1), project.name(), project.description(),
                            project.repositoryPath(), project.localPath(), project.remoteUrl(),
                            project.createdAt(), project.updatedAt());
                }
            }
            }
        });
    }

    public Optional<Project> findById(long id) {
        return SqliteStorage.call(() -> {
            synchronized (conn) {
            String sql = selectColumns() + "FROM projects WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(read(rs));
                }
            }
            }
        });
    }

    /**
     * Case-insensitive lookup by name, for callers that must not create duplicate
     * projects. Compares in Java ({@link String#equalsIgnoreCase}) rather than SQL
     * {@code COLLATE NOCASE}, which only folds ASCII letters — this also matches
     * names differing only in non-ASCII case (e.g. "München" vs "MÜNCHEN"). The
     * projects table is small (a personal project list), so a full scan is cheap;
     * the {@code projectsNameIndex} unique index (ASCII-only, see
     * {@link Database#applyMigrations}) is the concurrency backstop, not the
     * source of truth for this comparison.
     */
    public Optional<Project> findByName(String name) {
        for (Project project : findAll()) {
            if (project.name().equalsIgnoreCase(name)) {
                return Optional.of(project);
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<Project> findByRepositoryPath(String repositoryPath) {
        return findByPathColumn("repositoryPath", repositoryPath);
    }

    @Override
    public Optional<Project> findByLocalPath(String localPath) {
        return findByPathColumn("localPath", localPath);
    }

    private Optional<Project> findByPathColumn(String column, String path) {
        return SqliteStorage.call(() -> {
            synchronized (conn) {
            if (path == null || path.isBlank()) {
                return Optional.empty();
            }
            String sql = selectColumns() + "FROM projects WHERE " + column + " = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, path);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(read(rs));
                }
            }
            }
        });
    }

    /**
     * True if the exception is a violation of the {@code projectsNameIndex}
     * unique-name constraint — i.e. a concurrent insert won a name that this
     * caller was also trying to claim. Callers use this to fall back to
     * {@link #findByName} instead of failing outright.
     */
    public static boolean isDuplicateNameViolation(SQLException e) {
        return e instanceof org.sqlite.SQLiteException sqliteException
                && sqliteException.getResultCode() == org.sqlite.SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE;
    }

    public List<Project> findAll() {
        return SqliteStorage.call(() -> {
            synchronized (conn) {
            String sql = selectColumns() + "FROM projects ORDER BY name COLLATE NOCASE, id";
            try (PreparedStatement ps = conn.prepareStatement(sql);
                    ResultSet rs = ps.executeQuery()) {
                List<Project> results = new ArrayList<>();
                while (rs.next()) {
                    results.add(read(rs));
                }
                return results;
            }
            }
        });
    }

    public void update(Project project) {
        SqliteStorage.run(() -> {
            synchronized (conn) {
            String sql = "UPDATE projects SET name = ?, description = ?, repositoryPath = ?, localPath = ?, "
                    + "remoteUrl = ?, createdAt = ?, updatedAt = ? WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, project.name());
                ps.setString(2, project.description());
                ps.setString(3, project.repositoryPath());
                ps.setString(4, project.localPath());
                ps.setString(5, project.remoteUrl());
                ps.setString(6, project.createdAt());
                ps.setString(7, project.updatedAt());
                ps.setLong(8, project.id());
                ps.executeUpdate();
            }
            }
        });
    }

    public void delete(long id) {
        SqliteStorage.run(() -> {
            synchronized (conn) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM projects WHERE id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            }
        });
    }

    private static Project read(ResultSet rs) throws SQLException {
        return new Project(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("repositoryPath"),
                rs.getString("localPath"),
                rs.getString("remoteUrl"),
                rs.getString("createdAt"),
                rs.getString("updatedAt"));
    }

    private static String selectColumns() {
        return "SELECT id, name, description, repositoryPath, localPath, remoteUrl, createdAt, updatedAt ";
    }
}
