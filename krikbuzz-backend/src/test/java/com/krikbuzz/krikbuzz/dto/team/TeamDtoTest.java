package com.krikbuzz.krikbuzz.dto.team;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TeamDtoTest {
    private static final ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    private static final Validator validator = factory.getValidator();

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    private static void checkFields(String name, String code, String logo, String... invalidFields) {
        var create = new CreateTeamRequest(name, code, logo);
        var update = new UpdateTeamRequest(name, code, logo);
        for (Object request : new Object[]{create, update}) {
            assertThat(validator.validate(request))
                    .as("%s with code %s", request.getClass().getSimpleName(), code)
                    .extracting(v -> v.getPropertyPath().toString())
                    .containsOnly(invalidFields);
        }
    }

    @Test
    void acceptsInclusiveLimitsAndOptionalLogo() {
        checkFields("AB", "a1", null);
        checkFields("A".repeat(100), "A".repeat(10), "http://example.com/logo");
        String prefix = "https://example.com/";
        checkFields("India", "IND", prefix + "a".repeat(2048 - prefix.length()));
    }

    @Test
    void rejectsMissingBlankAndOutOfRangeNames() {
        checkFields(null, null, null, "name", "shortName");
        checkFields("   ", "   ", null, "name", "shortName");
        checkFields(" A ", " I ", null, "name", "shortName");
        checkFields("A".repeat(101), "B".repeat(11), null, "name", "shortName");
    }

    @Test
    void rejectsNonAlphanumericCodes() {
        checkFields("India", "I-N", null, "shortName");
        checkFields("India", "I N", null, "shortName");
    }

    @Test
    void rejectsMalformedUnsupportedAndOversizedLogos() {
        checkFields("India", "IND", "invalid", "logoUrl");
        checkFields("India", "IND", "ftp://example.com/logo", "logoUrl");
        String prefix = "https://example.com/";
        checkFields("India", "IND", prefix + "a".repeat(2049 - prefix.length()), "logoUrl");
    }

    @Test
    void normalizesWhitespaceBeforeValidation() {
        String logo = "https://example.com/logo";
        assertThat(new CreateTeamRequest(" India ", " IND ", " " + logo + " "))
                .isEqualTo(new CreateTeamRequest("India", "IND", logo));
        assertThat(new UpdateTeamRequest(" India ", " IND ", " " + logo + " "))
                .isEqualTo(new UpdateTeamRequest("India", "IND", logo));
        assertThat(new CreateTeamRequest("India", "IND", "  ").logoUrl()).isNull();
        assertThat(new UpdateTeamRequest("India", "IND", "  ").logoUrl()).isNull();
    }

    @Test
    void requiresPositiveManagerId() {
        for (Long id : new Long[]{null, 0L, -1L}) {
            assertThat(validator.validate(new AssignedManagerRequest(id)))
                    .extracting(v -> v.getPropertyPath().toString())
                    .containsExactly("managerId");
        }
        assertThat(validator.validate(new AssignedManagerRequest(1L))).isEmpty();
    }
}
