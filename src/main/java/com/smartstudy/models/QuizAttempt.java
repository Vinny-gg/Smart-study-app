package com.smartstudy.models;

import java.time.LocalDateTime;

public record QuizAttempt(int id, int setId, int score, int totalQuestions, double percentage,
                          LocalDateTime completedAt) {
}
