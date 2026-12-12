package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.BizSequence;
import com.crossborder.procurement.repo.BizSequenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Generates human readable, unique business numbers. REQUIRES_NEW keeps the
 * sequence consumption independent from the business transaction outcome.
 */
@Service
@RequiredArgsConstructor
public class NumberGenerator {

    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final BizSequenceRepository sequenceRepository;
    private final Clock clock;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public synchronized String next(String prefix) {
        BizSequence sequence = sequenceRepository.findForUpdate(prefix).orElseGet(() -> {
            BizSequence created = new BizSequence();
            created.setName(prefix);
            created.setNextVal(1);
            return created;
        });
        long value = sequence.getNextVal();
        sequence.setNextVal(value + 1);
        sequenceRepository.save(sequence);
        String date = LocalDate.now(clock).format(DATE);
        return prefix + "-" + date + "-" + String.format("%04d", value);
    }
}
