package com.tradex.execution.engine;

import com.tradex.execution.entity.ExecutionDeadLetter;
import com.tradex.execution.repository.ExecutionDeadLetterRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Records async matcher failures in an independent transaction so dead-letter entries
 * persist even when the order execution transaction rolls back.
 * Implements a bounded retry policy (max 5 attempts) with exponential backoff.
 */
@Service
public class ExecutionFailureRecorder {

    public static final int MAX_RETRY_ATTEMPTS = 5;
    private static final long BASE_BACKOFF_SECONDS = 5L;

    private static final Logger log = LoggerFactory.getLogger(ExecutionFailureRecorder.class);

    private final ExecutionDeadLetterRepository dlqRepository;

    public ExecutionFailureRecorder(ExecutionDeadLetterRepository dlqRepository) {
        this.dlqRepository = dlqRepository;
    }

    public boolean isEligibleForRetry(UUID orderId) {
        var opt = dlqRepository.findFirstByOrderIdAndResolvedFalse(orderId);
        if (opt.isEmpty()) return true;
        ExecutionDeadLetter dlq = opt.get();
        if (dlq.getAttemptCount() >= MAX_RETRY_ATTEMPTS) {
            return false;
        }
        long backoffSeconds = BASE_BACKOFF_SECONDS * (1L << Math.max(0, dlq.getAttemptCount() - 1));
        Instant nextAllowed = dlq.getLastAttemptAt().plus(Duration.ofSeconds(backoffSeconds));
        return !Instant.now().isBefore(nextAllowed);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID orderId, String errorCode, String errorMessage) {
        ExecutionDeadLetter dlq = dlqRepository.findFirstByOrderIdAndResolvedFalse(orderId)
                .orElseGet(() -> {
                    ExecutionDeadLetter n = new ExecutionDeadLetter();
                    n.setOrderId(orderId);
                    n.setAttemptCount(0);
                    return n;
                });
        dlq.setAttemptCount(dlq.getAttemptCount() + 1);
        dlq.setErrorCode(errorCode);
        dlq.setErrorMessage(errorMessage == null ? "Unknown execution failure" : errorMessage);
        dlqRepository.save(dlq);
        log.error("Recorded execution dead-letter for orderId={} attempt={}/{} code={} msg={}",
                orderId, dlq.getAttemptCount(), MAX_RETRY_ATTEMPTS, errorCode, errorMessage);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markResolved(UUID orderId) {
        dlqRepository.findFirstByOrderIdAndResolvedFalse(orderId).ifPresent(dlq -> {
            dlq.setResolved(true);
            dlqRepository.save(dlq);
        });
    }
}
