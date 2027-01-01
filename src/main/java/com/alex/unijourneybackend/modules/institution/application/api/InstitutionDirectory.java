package com.alex.unijourneybackend.modules.institution.application.api;

import java.util.Optional;

/** Who the university of this installation is: the only place to ask, so that a telephone number is changed once. */
public interface InstitutionDirectory {

    InstitutionProfile current();

    Optional<InstitutionLogo> logo();
}
