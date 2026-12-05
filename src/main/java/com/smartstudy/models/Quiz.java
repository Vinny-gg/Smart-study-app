package com.smartstudy.models;

import java.util.List;

public record Quiz(int setId, String setTitle, List<Question> questions) {
    public Quiz {
        questions = List.copyOf(questions);
    }

    public record Question(String prompt, List<String> options, String correctAnswer) {
        public Question {
            options = List.copyOf(options);
        }
    }
}
