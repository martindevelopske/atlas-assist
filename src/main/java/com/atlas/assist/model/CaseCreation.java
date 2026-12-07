package com.atlas.assist.model;

import com.atlas.assist.entity.SupportCase;

/** The case plus whether this call created it (201) or replayed an earlier identical request (200). */
public record CaseCreation(SupportCase supportCase, boolean created) {
}
