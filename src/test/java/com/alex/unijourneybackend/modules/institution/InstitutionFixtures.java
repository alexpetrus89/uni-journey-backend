package com.alex.unijourneybackend.modules.institution;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;

import javax.imageio.ImageIO;

import com.alex.unijourneybackend.modules.institution.application.api.InstitutionDirectory;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionLogo;
import com.alex.unijourneybackend.modules.institution.application.api.InstitutionProfile;
import com.alex.unijourneybackend.modules.institution.domain.model.BrandColor;
import com.alex.unijourneybackend.modules.institution.domain.model.Institution;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;

/** A university for the tests, made up on purpose unlike the one of the first migration. */
public final class InstitutionFixtures {

    private InstitutionFixtures() {}

    public static Institution levante(Language language) {
        return new Institution("Università del Levante", "Levante University", "UniLevante", new BrandColor("#7A1F3D"),
            "Corso Levante 10, 70100 Bari", "+39 080 111 1111", "segreteria@levante.test", "https://www.levante.test", language);
    }

    public static InstitutionDirectory directory(Language language) {
        return directory(language, null);
    }

    public static InstitutionDirectory directory(Language language, InstitutionLogo logo) {
        return new InstitutionDirectory() {
            @Override
            public InstitutionProfile current() {
                return InstitutionProfile.of(levante(language), logo == null ? null : "1");
            }

            @Override
            public Optional<InstitutionLogo> logo() {
                return Optional.ofNullable(logo);
            }
        };
    }

    public static byte[] image(String format, int width, int height) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
