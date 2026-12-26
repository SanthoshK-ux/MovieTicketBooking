package com.moviebooking.repository;

import com.moviebooking.model.QueueEntry;
import com.moviebooking.model.QueueStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QueueRepository extends JpaRepository<QueueEntry, Long> {

    List<QueueEntry> findByStatusInOrderByJoinedAtAsc(List<QueueStatus> statuses);

    List<QueueEntry> findByUserIdOrderByJoinedAtDesc(Long userId);

    List<QueueEntry> findByUserIdAndStatusInOrderByJoinedAtDesc(Long userId, List<QueueStatus> statuses);

    Optional<QueueEntry> findFirstByStatusOrderByJoinedAtAsc(QueueStatus status);

    Optional<QueueEntry> findTopByOrderByIdDesc();

    long countByStatus(QueueStatus status);

    long countByStatusIn(List<QueueStatus> statuses);
}
