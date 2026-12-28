package com.alex.unijourneybackend.infrastructure.web.mvc;

import org.springframework.boot.jackson.JacksonComponent;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdDeserializer;
import tools.jackson.databind.deser.jdk.StringDeserializer;

/**
 * Every string of a JSON body, refused when it holds the character U+0000 ({@code "\\u0000"}): valid
 * JSON, but PostgreSQL cannot store it in text or jsonb. Without this check the request reached the
 * database and came back as 503, "service unavailable", for what is a mistake of the caller (400).
 * Query and form parameters: the request firewall in {@code UniJourneyWebSecurityConfig}.
 */
@JacksonComponent
public class NullCharacterRejectingDeserializer extends StdDeserializer<String> {

    public NullCharacterRejectingDeserializer() {
        super(String.class);
    }

    @Override
    public String deserialize(JsonParser parser, DeserializationContext context) {
        String value = StringDeserializer.instance.deserialize(parser, context);
        if (value != null && value.indexOf('\0') >= 0)
            return context.reportInputMismatch(this, "The character U+0000 is not allowed");
        return value;
    }


}
