package com.iqbalmz.ledgerapi.persistence;

import com.iqbalmz.ledgerapi.domain.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferRepository extends JpaRepository<Transfer, Long> {
}
