package com.smartstudy.models;

import java.time.LocalDateTime;

public record StudySet(int id, String title, String description, LocalDateTime createdAt) {
    @Override
    public String toString() {
        return title;
    }
}
