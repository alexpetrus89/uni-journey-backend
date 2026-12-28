package com.alex.unijourneybackend.infrastructure.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.DatabindException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

class NullCharacterRejectingDeserializerTest {

    record Body(String name, List<String> tags) {}

    private final JsonMapper mapper = JsonMapper.builder()
        .addModule(new SimpleModule().addDeserializer(String.class, new NullCharacterRejectingDeserializer()))
        .build();

    @Test
    void ordinaryTextIsReadAsBefore() {
        Body body = mapper.readValue("{\"name\":\"Perché \\u00e8 \\n\",\"tags\":[\"a\",null]}", Body.class);

        assertThat(body.name()).isEqualTo("Perché è \n");
        assertThat(body.tags()).containsExactly("a", null);
    }

    @Test
    void theNullCharacterIsRefusedWhereverItIs() {
        for (String json : List.of("{\"name\":\"a\\u0000b\"}", "{\"tags\":[\"\\u0000\"]}"))
            assertThatThrownBy(() -> mapper.readValue(json, Body.class))
                .isInstanceOf(DatabindException.class).hasMessageContaining("U+0000");
    }


}
