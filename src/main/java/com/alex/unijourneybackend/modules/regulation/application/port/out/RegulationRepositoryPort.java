package com.alex.unijourneybackend.modules.regulation.application.port.out;

import java.util.List;

import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.regulation.application.readmodel.VersionedRegulation;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

public interface RegulationRepositoryPort {

    /** From the last to the first. */
    List<VersionedRegulation> findAll();

    /** False when one already begins in that year. */
    boolean add(Regulation regulation);

    /** @throws com.alex.unijourneybackend.common.domain.exception.ConcurrentUpdateException when the version is not the saved one */
    void update(Regulation regulation, long version);

    void delete(AcademicYear firstYear);
}
