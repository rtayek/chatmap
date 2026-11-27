package chatmap.application.port.persistence;

import java.util.List;
import java.util.Optional;

import chatmap.domain.WorkerArtifact;
import chatmap.domain.WorkerAssignment;
import chatmap.domain.WorkerLifecycleEvent;
import chatmap.domain.WorkerLifecycleState;
import chatmap.domain.WorkerSemanticHandoff;
import chatmap.domain.WorkerSession;

/** Persistence operations for the worker-lifecycle continuity experiment. */
public interface WorkerLifecycleStore {
    WorkerAssignment insertAssignment(WorkerAssignment assignment);

    WorkerSession insertSession(WorkerSession session);

    WorkerLifecycleEvent insertEvent(WorkerLifecycleEvent event);

    WorkerSession updateSessionState(long sessionId, WorkerLifecycleState state, String updatedAt);

    WorkerArtifact insertArtifact(WorkerArtifact artifact);

    WorkerSemanticHandoff insertHandoff(WorkerSemanticHandoff handoff);

    Optional<WorkerAssignment> findAssignment(long assignmentId);

    Optional<WorkerSession> findSession(long sessionId);

    Optional<WorkerSession> findSessionByAssignment(long assignmentId);

    List<WorkerLifecycleEvent> findEvents(long sessionId);

    List<WorkerArtifact> findArtifacts(long sessionId);

    Optional<WorkerSemanticHandoff> findHandoff(long sessionId);

    List<WorkerAssignment> findSuccessorAssignments(long predecessorSessionId);
}
