package com.flagforge.evaluation.engine;

import com.flagforge.evaluation.model.Operator;

import java.util.Arrays;
import java.util.List;

public interface OperatorStrategy {
    boolean evaluate(Object userAttributeValue, String conditionTargetValue);

    static OperatorStrategy getStrategy(Operator operator) {
        return switch (operator) {
            case EQUALS -> (attr, target) -> attr != null && attr.toString().equalsIgnoreCase(target.trim());
            case NOT_EQUALS -> (attr, target) -> attr == null || !attr.toString().equalsIgnoreCase(target.trim());
            case IN -> (attr, target) -> {
                if (attr == null) return false;
                List<String> items = Arrays.stream(target.split(","))
                        .map(String::trim)
                        .map(String::toLowerCase)
                        .toList();
                return items.contains(attr.toString().trim().toLowerCase());
            };
            case NOT_IN -> (attr, target) -> {
                if (attr == null) return true;
                List<String> items = Arrays.stream(target.split(","))
                        .map(String::trim)
                        .map(String::toLowerCase)
                        .toList();
                return !items.contains(attr.toString().trim().toLowerCase());
            };
            case CONTAINS -> (attr, target) -> attr != null && attr.toString().toLowerCase().contains(target.toLowerCase());
            case STARTS_WITH -> (attr, target) -> attr != null && attr.toString().toLowerCase().startsWith(target.toLowerCase());
            case GREATER_THAN -> (attr, target) -> {
                if (attr == null) return false;
                try {
                    return Double.parseDouble(attr.toString()) > Double.parseDouble(target);
                } catch (NumberFormatException e) {
                    return false;
                }
            };
            case LESS_THAN -> (attr, target) -> {
                if (attr == null) return false;
                try {
                    return Double.parseDouble(attr.toString()) < Double.parseDouble(target);
                } catch (NumberFormatException e) {
                    return false;
                }
            };
        };
    }
}
