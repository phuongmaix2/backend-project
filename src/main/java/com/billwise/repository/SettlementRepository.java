package com.billwise.repository;

import com.billwise.domain.Settlement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SettlementRepository
        extends JpaRepository<Settlement, Long> {

    List<Settlement> findByGroupIdOrderByCreatedAtAscIdAsc(
            Long groupId);

    boolean existsByGroupIdAndPayerIdOrGroupIdAndPayeeId(
            Long payerGroupId,
            Long payerId,
            Long payeeGroupId,
            Long payeeId);
}
