package com.moviebooking.service;

import com.moviebooking.model.QueueEntry;
import com.moviebooking.model.QueueStatus;
import com.moviebooking.model.User;
import com.moviebooking.repository.QueueRepository;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class QueueService {

    /** Approximate minutes to serve one queue customer at the food counter. */
    private static final int MINUTES_PER_CUSTOMER = 5;

    private final QueueRepository queueRepository;

    public QueueService(QueueRepository queueRepository) {
        this.queueRepository = queueRepository;
    }

    @Transactional
    public QueueEntry join(User user) {
        List<QueueStatus> active = List.of(QueueStatus.WAITING, QueueStatus.CALLED);
        if (!queueRepository.findByUserIdAndStatusInOrderByJoinedAtDesc(user.getId(), active).isEmpty()) {
            throw new IllegalStateException("You are already in the queue.");
        }
        int nextNumber = queueRepository.findTopByOrderByIdDesc()
                .map(e -> e.getQueueNumber() + 1)
                .orElse(1);
        return queueRepository.save(new QueueEntry(user, nextNumber));
    }

    @Transactional
    public void leave(User user) {
        List<QueueStatus> active = List.of(QueueStatus.WAITING, QueueStatus.CALLED);
        queueRepository.findByUserIdAndStatusInOrderByJoinedAtDesc(user.getId(), active)
                .forEach(entry -> {
                    entry.setStatus(QueueStatus.CANCELLED);
                    queueRepository.save(entry);
                });
    }

    public QueueEntry myActiveEntry(User user) {
        List<QueueStatus> active = List.of(QueueStatus.WAITING, QueueStatus.CALLED);
        List<QueueEntry> mine = queueRepository.findByUserIdAndStatusInOrderByJoinedAtDesc(user.getId(), active);
        return mine.isEmpty() ? null : mine.get(0);
    }

    public QueueEntry currentServing() {
        return queueRepository.findFirstByStatusOrderByJoinedAtAsc(QueueStatus.CALLED).orElse(null);
    }

    public int positionOf(QueueEntry entry) {
        List<QueueEntry> waiting = queueRepository.findByStatusInOrderByJoinedAtAsc(List.of(QueueStatus.WAITING));
        int index = waiting.stream().filter(e -> e.getId().equals(entry.getId())).findFirst()
                .map(waiting::indexOf).orElse(-1);
        return index + 1;
    }

    public int estimatedWaitMinutes(QueueEntry entry) {
        int position = positionOf(entry);
        return Math.max(position, 0) * MINUTES_PER_CUSTOMER;
    }

    public long waitingCount() {
        return queueRepository.countByStatus(QueueStatus.WAITING);
    }

    public long activeCount() {
        return queueRepository.countByStatusIn(List.of(QueueStatus.WAITING, QueueStatus.CALLED));
    }

    public List<QueueEntry> activeEntries() {
        return queueRepository.findByStatusInOrderByJoinedAtAsc(List.of(QueueStatus.WAITING, QueueStatus.CALLED));
    }

    public List<QueueEntry> allEntries() {
        return queueRepository.findByStatusInOrderByJoinedAtAsc(List.of(QueueStatus.WAITING, QueueStatus.CALLED,
                QueueStatus.COMPLETED, QueueStatus.CANCELLED));
    }

    /** Calls the next waiting customer (admin action). */
    @Transactional
    public QueueEntry callNext() {
        queueRepository.findFirstByStatusOrderByJoinedAtAsc(QueueStatus.CALLED).ifPresent(serving -> {
            serving.setStatus(QueueStatus.COMPLETED);
            queueRepository.save(serving);
        });
        return queueRepository.findFirstByStatusOrderByJoinedAtAsc(QueueStatus.WAITING)
                .map(next -> {
                    next.setStatus(QueueStatus.CALLED);
                    return queueRepository.save(next);
                })
                .orElse(null);
    }

    @Transactional
    public void complete(@NonNull Long id) {
        updateStatus(id, QueueStatus.COMPLETED);
    }

    @Transactional
    public void cancel(@NonNull Long id) {
        updateStatus(id, QueueStatus.CANCELLED);
    }

    private void updateStatus(@NonNull Long id, QueueStatus status) {
        QueueEntry entry = queueRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Queue entry not found."));
        entry.setStatus(status);
        queueRepository.save(entry);
    }
}
