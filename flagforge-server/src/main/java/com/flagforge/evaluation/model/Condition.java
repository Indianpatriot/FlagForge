package com.flagforge.evaluation.model;

public record Condition(
        String attribute,
        Operator operator,
        String value
) {
}
