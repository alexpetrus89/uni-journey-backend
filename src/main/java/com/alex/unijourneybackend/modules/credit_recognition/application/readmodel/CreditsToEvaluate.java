package com.alex.unijourneybackend.modules.credit_recognition.application.readmodel;


/** A row of the professor's list. */
public record CreditsToEvaluate(CreditRecognitionView file, String firstName, String lastName) {}
