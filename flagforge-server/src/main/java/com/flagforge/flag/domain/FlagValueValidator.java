package com.flagforge.flag.domain;

import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class FlagValueValidator {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private FlagValueValidator() {
    }

    public static void validate(FlagType type, String value) {
        if (value == null) {
            throw new IllegalArgumentException("Flag config value cannot be null");
        }
        switch (type) {
            case BOOLEAN -> {
                if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                    throw new IllegalArgumentException("Value '" + value + "' is not a valid boolean (expected 'true' or 'false')");
                }
            }
            case NUMERIC -> {
                try {
                    Double.parseDouble(value);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Value '" + value + "' is not a valid numeric value");
                }
            }
            case JSON -> {
                try {
                    OBJECT_MAPPER.readTree(value);
                } catch (JacksonException e) {
                    throw new IllegalArgumentException("Value '" + value + "' is not valid JSON: " + e.getMessage());
                }
            }
            case STRING -> {
                // String accepts any non-null string
            }
        }
    }
}
