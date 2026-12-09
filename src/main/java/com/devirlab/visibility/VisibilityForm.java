package com.devirlab.visibility;

import com.devirlab.domain.VisibilityLevel;
import jakarta.validation.constraints.NotNull;

public record VisibilityForm(@NotNull VisibilityLevel visibilityLevel) {
}