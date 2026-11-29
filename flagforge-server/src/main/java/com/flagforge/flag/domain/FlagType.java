package com.flagforge.flag.domain;

public enum FlagType {
    BOOLEAN,
    STRING,
    NUMERIC,
    JSON;

    public String getDefaultValue() {
        return switch (this) {
            case BOOLEAN -> "false";
            case STRING -> "";
            case NUMERIC -> "0";
            case JSON -> "{}";
        };
    }
}
