package com.alex.unijourneybackend.modules.credit_recognition.web.dto;

import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditEvaluation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectCreditsRequest(@NotBlank @Size(max = CreditEvaluation.NOTE_MAX_LENGTH) String reasons) {}
