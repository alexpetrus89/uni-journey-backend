package com.alex.unijourneybackend.modules.institution.web.model;

import org.springframework.hateoas.RepresentationModel;

import com.alex.unijourneybackend.modules.institution.application.readmodel.InstitutionSettings;
import com.alex.unijourneybackend.modules.institution.domain.model.Institution;

/** HAL representation of the profile to change: {@code update}, {@code change-logo} and, when there is one, {@code remove-logo}. */
public class InstitutionSettingsModel extends RepresentationModel<InstitutionSettingsModel> {

    private final Institution institution;
    private final String logoVersion;
    private final long version;

    public InstitutionSettingsModel(InstitutionSettings settings) {
        this.institution = settings.institution();
        this.logoVersion = settings.logoVersion();
        this.version = settings.version();
    }

    public String getName() { return institution.name(); }
    public String getEnglishName() { return institution.englishName(); }
    public String getShortName() { return institution.shortName(); }
    public String getColor() { return institution.color().value(); }
    public String getAddress() { return institution.address(); }
    public String getPhone() { return institution.phone(); }
    public String getEmail() { return institution.email(); }
    public String getWebsite() { return institution.website(); }
    public String getLanguage() { return institution.language().name(); }
    public String getLogoVersion() { return logoVersion; }
    public long getVersion() { return version; }
}
