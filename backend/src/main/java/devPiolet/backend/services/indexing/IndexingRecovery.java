package devPiolet.backend.services.indexing;

import java.time.Instant;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import devPiolet.backend.entity.IndexStatus;
import devPiolet.backend.repository.RepositoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Indexing jobs only live in memory, so a restart stops them halfway.
 * When the app starts, any repo still marked INDEXING is set to FAILED,
 * so the user sees why and can click "Index" again.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IndexingRecovery {

    static final String INTERRUPTED_MESSAGE =
            "Indexing was interrupted because the server restarted. Click Index to try again.";

    private final RepositoryRepository repositoryRepository;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void failInterruptedJobs() {
        int count = repositoryRepository.moveAllFromStatus(
                IndexStatus.INDEXING, IndexStatus.FAILED, INTERRUPTED_MESSAGE, Instant.now());
        if (count > 0) {
            log.warn("Marked {} interrupted indexing job(s) as FAILED", count);
        }
    }
}
