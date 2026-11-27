package chatmap.application.port.persistence;

import java.util.List;
import java.util.Optional;

import chatmap.domain.Project;

/** Application-facing persistence operations for projects. */
public interface ProjectStore {

    Project insert(Project project);

    Optional<Project> findById(long id);

    Optional<Project> findByName(String name);

    Optional<Project> findByRepositoryPath(String repositoryPath);

    Optional<Project> findByLocalPath(String localPath);

    List<Project> findAll();

    void update(Project project);

    void delete(long id);
}
