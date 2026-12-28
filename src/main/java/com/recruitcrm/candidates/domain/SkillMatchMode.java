package com.recruitcrm.candidates.domain;

import java.util.Locale;

/**
 * Controls how multiple skill filters are combined.
 */
public enum SkillMatchMode {
    ALL,
    ANY;

    public static SkillMatchMode fromString(String value) {
        if (value == null || value.isBlank()) {
            return ALL;
        }
        return SkillMatchMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
