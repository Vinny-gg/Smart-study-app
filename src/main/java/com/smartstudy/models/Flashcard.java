package com.smartstudy.models;

import java.time.LocalDateTime;

public record Flashcard(int id, int setId, String front, String back, Status status, LocalDateTime createdAt) {
    public enum Status {
        KNOWN, NEEDS_REVIEW
    }
}
