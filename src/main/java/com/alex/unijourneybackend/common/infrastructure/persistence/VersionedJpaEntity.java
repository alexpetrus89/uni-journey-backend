package com.alex.unijourneybackend.common.infrastructure.persistence;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;

@MappedSuperclass
public abstract class VersionedJpaEntity {

    @Version private Long version;
    public Long getVersion() { return version; }


}


